package com.mtgscanner.scan

/**
 * The brief's cooldown: the same card re-identified within the window is one physical card
 * still in front of the camera, not a second copy. A different card is never blocked.
 * The clock is injected so the boundary is testable without waiting real time.
 */
class CooldownGate(
    private val windowMillis: Long = 750,
    private val clock: () -> Long = { System.currentTimeMillis() },
) {
    private val lastAccepted = HashMap<String, Long>()

    /** True if this card may be added now; records the acceptance when it does. */
    fun accept(cardKey: String): Boolean {
        val now = clock()
        val last = lastAccepted[cardKey]
        if (last != null && now - last < windowMillis) return false
        lastAccepted[cardKey] = now
        return true
    }

    /** Test seam: advance the notion of now without sleeping. */
    fun reset() = lastAccepted.clear()
}
