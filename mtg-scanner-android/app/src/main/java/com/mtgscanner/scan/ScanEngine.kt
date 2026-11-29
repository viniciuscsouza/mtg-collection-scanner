package com.mtgscanner.scan

import android.graphics.Bitmap
import android.graphics.Matrix
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.recognition.Recognizer

/**
 * One continuous scan pipeline: a camera frame in, an accepted CardIdentity out.
 * Runs off the main thread. Frames are downscaled before OCR because ML Kit does not
 * need full resolution and every extra pixel costs latency on the hot path (the brief's
 * "resolucao moderada da camera" rule). Cooldown and add decisions live in ScanSession,
 * not here, so both are unit-testable with a fixed frame.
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
    var lastCardBox: NRect? = null
        private set
    var lastFrameAspect: Float = 0.56f
        private set
    val acceptedCount: Int get() = session.acceptedCount
    val lastIdentity: CardIdentity? get() = session.lastIdentity

    /** True if a frame may be processed now; enforces the brief's ~300-500ms cadence so the
     *  camera never floods the OCR/UI with back-to-back frames on a cold device. */
    fun dueForFrame(): Boolean = budget.due()

    /** Feed one decoded, rotation-corrected frame. Returns the identity if it was counted. */
    suspend fun onFrame(bitmap: Bitmap): CardIdentity? {
        val scaled = downscale(bitmap, 720)
        lastFrameAspect = scaled.width.toFloat() / scaled.height
        val frame = recognizer.recognize(scaled)
        lastCardBox = CardBox.fromLines(frame.lines)
        val footer = frame.lines.filter { it.bottom > 0.86f }
        var identity = engine.matchFooter(footer)
        var cropLines: List<com.mtgscanner.match.OcrLine>? = null
        if (identity == null && frame.lines.isNotEmpty()) {
            // Brief: "pre-processamento leve (crop da regiao do collector number)". A small
            // footer that full-frame OCR misses gets one focused pass: bottom band, upscaled.
            // Skipped on empty frames - cropping blank space would only add latency.
            val crop = footerCrop(scaled)
            if (crop != null) {
                val cropFrame = recognizer.recognize(crop)
                cropLines = cropFrame.lines
                if (crop !== scaled) crop.recycle()
                identity = engine.matchFooter(cropLines)
                if (identity != null) {
                    // the crop pass found the footer the full pass missed; widen the box to it
                    val cropBox = CardBox.fromLines(cropLines)
                    if (cropBox != null) {
                        val mapped = NRect(
                            cropBox.left, (0.78f + cropBox.top * 0.22f),
                            cropBox.right, (0.78f + cropBox.bottom * 0.22f),
                        )
                        lastCardBox = CardBox.union(lastCardBox, mapped)
                    }
                }
            }
        }
        // Brief priority: exact set+number first; names only as fallback.
        identity = identity
            ?: engine.matchNameWithSet(frame.lines, engine.setHintFromFooter(footer))
            ?: engine.matchNameOnly(frame.lines)
        if (scaled !== bitmap) scaled.recycle()
        if (identity == null) {
            // Presence rule from the bench finding: a still glossy card flickers between
            // readable footer and none, but its BODY text stays readable. Only frames with
            // no text at all count as "the card left". Readable-but-unmatched keeps presence,
            // so a held card never re-arms its own count.
            val cardVisible = frame.lines.isNotEmpty() || (cropLines?.isNotEmpty() == true)
            if (!cardVisible) {
                session.noteMiss()
                if (missLogCounter++ % 30 == 0) {
                    android.util.Log.i("SCAN", "empty-frame miss at ${"%.1f".format(frame.ocrMillis)}ms ocr")
                }
            }
            return null
        }
        return if (session.submit(identity)) identity else null
    }

    /** Bottom 22% band of the frame, scaled up 2.5x for the tiny collector print. */
    private fun footerCrop(src: Bitmap): Bitmap? {
        val top = (src.height * 0.78f).toInt()
        if (top >= src.height - 8) return null
        val band = Bitmap.createBitmap(src, 0, top, src.width, src.height - top)
        val up = Bitmap.createScaledBitmap(band, (band.width * 2.5f).toInt(), (band.height * 2.5f).toInt(), true)
        band.recycle()
        return up
    }

    /** Debug hook: feed an identity straight through the session gate (same add path). */
    suspend fun submitExternal(identity: CardIdentity): Boolean = session.submit(identity)

    fun resetSession() = session.clear()

    /** Undo support: pop the last counted frame's identity. */
    fun uncountLast(): Boolean {
        val before = session.acceptedCount
        session.uncount()
        return session.acceptedCount < before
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
