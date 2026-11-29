package com.mtgscanner.scan

import com.mtgscanner.match.CardIdentity

/**
 * One continuous-scan session: frames come in, accepted identities arrive at the collector.
 * The collector callback runs only after the cooldown gate has allowed the add, which is the
 * point where the real collection write (Room) will be hooked in the build stage.
 */
class ScanSession(
    private val gate: CooldownGate = CooldownGate(),
    private val onAccepted: (CardIdentity) -> Unit = {},
) {
    var acceptedCount = 0
        private set
    var lastIdentity: CardIdentity? = null
        private set
    val sessionCounts = HashMap<String, Int>()

    /** Feed one recognized identity; returns true when it was counted as a new card. */
    fun submit(identity: CardIdentity): Boolean {
        val key = "${identity.card.scryfallId}"
        if (!gate.accept(key)) return false
        lastIdentity = identity
        acceptedCount++
        val base = identity.card.scryfallId
        sessionCounts[base] = (sessionCounts[base] ?: 0) + 1
        onAccepted(identity)
        return true
    }

    /** Force the next occurrence of a card to count (the "this is another copy" tap). */
    fun forceAllow(cardKey: String) {
        // Removing the cooldown entry makes the next submit accepted immediately.
        gate.reset()
    }

    /** Undo hook (depth seam): the session counter steps back one. */
    fun uncount() {
        if (acceptedCount > 0) acceptedCount--
    }

    /** Start a clean session count (the LIMPAR button). */
    fun clear() {
        acceptedCount = 0
        lastIdentity = null
        sessionCounts.clear()
        gate.reset()
    }
}
