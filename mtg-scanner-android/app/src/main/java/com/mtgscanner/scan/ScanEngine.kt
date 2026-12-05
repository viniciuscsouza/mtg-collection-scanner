package com.mtgscanner.scan

import android.graphics.Bitmap
import android.graphics.Matrix
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.match.OcrLine
import com.mtgscanner.recognition.Recognizer
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * One continuous scan pipeline: a camera frame in, an accepted CardIdentity out.
 * Runs off the main thread. Frames are downscaled moderately before full-frame OCR,
 * while the dedicated footer crop operates on the original high-resolution frame so
 * tiny 4pt collector numbers remain legible.
 */
class ScanEngine(
    private val recognizer: Recognizer,
    private val engine: MatchingEngine,
    private val session: ScanSession,
    private val frameIntervalMillis: Long = 400,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val budget: FrameBudget = FrameBudget(frameIntervalMillis, clock),
) {
    private var missLogCounter = 0
    /** One frame lifecycle at a time, including the suspend Room write inside submit(). */
    private val mutex = Mutex()
    @Volatile
    var lastCardBox: NRect? = null
        private set
    @Volatile
    var lastFrameAspect: Float = 0.56f
        private set
    val acceptedCount: Int get() = session.acceptedCount
    val lastIdentity: CardIdentity? get() = session.lastIdentity

    /** True if a frame may be processed now; enforces the brief's ~300-500ms cadence. */
    fun dueForFrame(): Boolean = budget.due()

    /** Feed one decoded, rotation-corrected frame. Returns the identity if it was counted. */
    suspend fun onFrame(bitmap: Bitmap): CardIdentity? = mutex.withLock {
        onFrameLocked(bitmap)
    }

    private suspend fun onFrameLocked(bitmap: Bitmap): CardIdentity? {
        val scaled = downscale(bitmap, 960)
        val frame = try {
            lastFrameAspect = scaled.width.toFloat() / scaled.height
            recognizer.recognize(scaled)
        } finally {
            if (scaled !== bitmap) scaled.recycle()
        }

        lastCardBox = CardBox.fromLines(frame.lines)
        val headerHint = engine.nameLine(frame.lines)
        val maxBottom = frame.lines.maxOfOrNull { it.bottom } ?: 1f
        val footer = selectFooterLines(frame.lines, maxBottom)

        var identity = engine.matchFooter(footer, headerHint)
        var cropLines: List<OcrLine>? = null
        var cropTopFrac = 0.74f
        var cropHeightFrac = 0.26f

        if (identity == null && frame.lines.isNotEmpty()) {
            val band = computeFooterBand(maxBottom)
            cropTopFrac = band.first
            cropHeightFrac = band.second - band.first
            val crop = footerCrop(bitmap, band.first, band.second)
            if (crop != null) {
                val cropFrame = try {
                    recognizer.recognize(crop)
                } finally {
                    crop.recycle()
                }
                cropLines = cropFrame.lines
                identity = engine.matchFooter(cropLines, headerHint)
                if (identity != null) {
                    val cropBox = CardBox.fromLines(cropLines)
                    if (cropBox != null) {
                        val mapped = NRect(
                            cropBox.left,
                            (cropTopFrac + cropBox.top * cropHeightFrac),
                            cropBox.right,
                            (cropTopFrac + cropBox.bottom * cropHeightFrac),
                        )
                        lastCardBox = CardBox.union(lastCardBox, mapped)
                    }
                }
            }
        }

        val combinedFooter = if (cropLines != null) footer + cropLines else footer
        val setHint = engine.setHintFromFooter(footer)
            ?: cropLines?.let { engine.setHintFromFooter(it) }

        identity = identity
            ?: engine.matchNameWithNumber(frame.lines, combinedFooter)
            ?: setHint?.let { engine.matchNameWithSet(frame.lines, it) }
            ?: engine.matchNameOnly(frame.lines)

        if (identity == null) {
            val cardVisible = frame.lines.isNotEmpty() || (cropLines?.isNotEmpty() == true)
            if (cardVisible) {
                session.noteReadable()
            } else {
                session.noteMiss()
                if (missLogCounter++ % 30 == 0) {
                    android.util.Log.i("SCAN", "empty-frame miss at ${"%.1f".format(frame.ocrMillis)}ms ocr")
                }
            }
            return null
        }
        return if (session.submit(identity)) identity else null
    }

    /**
     * Select footer lines dynamically so cards framed inside the UI guide (y ~ 0.19..0.72)
     * as well as full-frame card images (y ~ 0.0..1.0) both include their bottom text lines.
     */
    private fun selectFooterLines(lines: List<OcrLine>, maxBottom: Float): List<OcrLine> =
        lines.filter {
            it.bottom > 0.82f || (maxBottom >= 0.50f && it.bottom >= maxBottom - 0.16f && it.top >= 0.45f)
        }

    /** Vertical normalized [top, bottom] band for the high-res footer crop. */
    private fun computeFooterBand(maxBottom: Float): Pair<Float, Float> =
        if (maxBottom in 0.48f..0.85f) {
            val top = (maxBottom - 0.18f).coerceAtLeast(0.42f)
            val bottom = (maxBottom + 0.06f).coerceAtMost(1.0f)
            top to bottom
        } else {
            0.74f to 1.0f
        }

    /** High-res footer band upscaled 2.5x from the original camera frame for small collector print. */
    private fun footerCrop(src: Bitmap, topFrac: Float, bottomFrac: Float): Bitmap? {
        val top = (src.height * topFrac).toInt().coerceIn(0, src.height - 1)
        val bottom = (src.height * bottomFrac).toInt().coerceIn(top + 1, src.height)
        val bandH = bottom - top
        if (bandH < 8) return null
        val band = Bitmap.createBitmap(src, 0, top, src.width, bandH)
        val targetW = (band.width * 2.5f).toInt().coerceAtMost(2400).coerceAtLeast(band.width)
        val targetH = (band.height * 2.5f).toInt().coerceAtMost(1000).coerceAtLeast(band.height)
        val up = Bitmap.createScaledBitmap(band, targetW, targetH, true)
        if (up !== band) band.recycle()
        return up
    }

    /**
     * Debug hook: feed an identity straight through the session gate (same add path).
     * [sightings] lets the debug simulator deliver the two consecutive reads confirmation
     * requires atomically, so a camera frame with no text cannot cancel the pending read
     * between them.
     */
    suspend fun submitExternal(identity: CardIdentity, sightings: Int = 1): Boolean = mutex.withLock {
        var accepted = false
        repeat(sightings.coerceAtLeast(1)) {
            if (session.submit(identity)) accepted = true
        }
        accepted
    }

    suspend fun resetSession() = mutex.withLock { session.clear() }

    /** Undo support: pop the last counted frame's identity. */
    suspend fun uncountLast(): Boolean = mutex.withLock {
        val before = session.acceptedCount
        session.uncount()
        session.acceptedCount < before
    }

    private fun downscale(src: Bitmap, maxDim: Int): Bitmap {
        val long = maxOf(src.width, src.height)
        if (long <= maxDim) return src
        val ratio = maxDim.toFloat() / long
        val w = (src.width * ratio).toInt().coerceAtLeast(1)
        val h = (src.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, w, h, true)
    }

    companion object {
        fun rotate(src: Bitmap, degrees: Float): Bitmap {
            if (degrees == 0f) return src
            val m = Matrix().apply { postRotate(degrees) }
            return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
        }
    }
}
