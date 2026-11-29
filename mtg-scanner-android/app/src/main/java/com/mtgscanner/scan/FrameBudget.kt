package com.mtgscanner.scan

/**
 * The brief's frame cadence: "a cada ~300-500ms um frame é enviado para o Recognition Service".
 * The camera delivers far faster than that; without this budget every frame would start an OCR
 * job and every OCR result would recompose the screen, which is exactly how the preview stalls.
 * Clock is injected so the boundary is a unit test, not a sleep.
 */
class FrameBudget(
    private val intervalMillis: Long = 400,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    // 0, not MIN_VALUE: currentTimeMillis() - MIN_VALUE overflows and would swallow the
    // very first frame. Any wall clock is already past the interval from 0.
    private var lastProcessed = 0L

    fun due(): Boolean {
        val now = clock()
        if (now - lastProcessed < intervalMillis) return false
        lastProcessed = now
        return true
    }
}
