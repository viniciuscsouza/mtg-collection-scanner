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
    val acceptedCount: Int get() = session.acceptedCount
    val lastIdentity: CardIdentity? get() = session.lastIdentity

    /** True if a frame may be processed now; enforces the brief's ~300-500ms cadence so the
     *  camera never floods the OCR/UI with back-to-back frames on a cold device. */
    fun dueForFrame(): Boolean = budget.due()

    /** Feed one decoded, rotation-corrected frame. Returns the identity if it was counted. */
    suspend fun onFrame(bitmap: Bitmap): CardIdentity? {
        val scaled = downscale(bitmap, 720)
        val frame = recognizer.recognize(scaled)
        if (scaled !== bitmap) scaled.recycle()
        val footer = frame.lines.filter { it.bottom > 0.86f }
        // Brief priority: exact set+number, then fuzzy name+set, then fuzzy name alone.
        val identity = engine.matchFooter(footer)
            ?: engine.matchNameWithSet(frame.lines, engine.setHintFromFooter(footer))
            ?: engine.matchNameOnly(frame.lines)
            ?: return null
        return if (session.submit(identity)) identity else null
    }

    /** Debug hook: feed an identity straight through the session gate (same add path). */
    fun submitExternal(identity: CardIdentity): Boolean = session.submit(identity)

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
