package com.mtgscanner.scan

import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.Stage
import com.mtgscanner.match.TextNorm

/**
 * One continuous-scan session. Three rules, each from a measured failure:
 *  1. CONFIRM: an identity counts only after two consecutive reads of the SAME card within
 *     [confirmWindowMillis]. A single frame, no matter how confident, is never a copy.
 *     If two consecutive reads share the same normalized card name, the higher-precision
 *     stage (SET_NUMBER / FUZZY_NAME_SET over FUZZY_NAME) wins confirmation.
 *  2. PRESENCE: a card that stays in the frame is ONE copy. A second copy counts only after
 *     the card leaves: [requiredMisses] frames in a row with no readable text at all
 *     (readable-but-unmatched keeps presence, so focus hunting cannot re-arm the count).
 *     While the card remains present (!cardGone), a reprint oscillation on the same card
 *     name never counts as a second physical copy.
 *  3. DEBOUNCE: the gate keeps back-to-back identical counts outside the window apart.
 * [onAccepted] is SUSPEND and awaited BEFORE the count moves: the Room write is the commit
 * point of a scan.
 */
class ScanSession(
    private val gate: CooldownGate = CooldownGate(),
    private val requiredMisses: Int = 4,
    private val confirmWindowMillis: Long = 2000,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val onAccepted: suspend (CardIdentity) -> Unit = {},
) {
    var acceptedCount = 0
        private set
    var lastIdentity: CardIdentity? = null
        private set
    val sessionCounts = HashMap<String, Int>()

    private var lastCountedKey: String? = null
    private var lastCountedNameNorm: String? = null
    private var missStreak = 0
    private var cardGone = true
    private var pending: CardIdentity? = null
    private var pendingAt = 0L

    /** A frame with no text at all feeds the presence gap. */
    fun noteMiss() {
        pending = null   // a vanished card cancels an unconfirmed sighting
        missStreak++
        if (missStreak >= requiredMisses) cardGone = true
    }

    /** Feed one recognized identity. Returns true only when the write callback completed. */
    suspend fun submit(identity: CardIdentity): Boolean {
        missStreak = 0
        val now = clock()
        val p = pending
        val nameNorm = TextNorm.name(identity.card.name)

        val resolvedIdentity: CardIdentity
        if (p != null && now - pendingAt <= confirmWindowMillis) {
            val samePrinting = p.card.scryfallId == identity.card.scryfallId
            val sameName = TextNorm.name(p.card.name) == nameNorm
            if (samePrinting) {
                resolvedIdentity = identity
                pending = null
            } else if (sameName && p.stage != identity.stage) {
                // Upgrade pending fuzzy read when a consecutive frame resolves set/number,
                // or keep the higher-precision reading if one frame regressed to name-only.
                resolvedIdentity = if (stageRank(identity.stage) <= stageRank(p.stage)) identity else p
                pending = null
            } else {
                pending = identity
                pendingAt = now
                return false
            }
        } else {
            pending = identity
            pendingAt = now
            return false     // sighting 1 of 2
        }

        val key = resolvedIdentity.card.scryfallId
        val resolvedNameNorm = TextNorm.name(resolvedIdentity.card.name)
        val sameHeldCardName = !cardGone && resolvedNameNorm == lastCountedNameNorm
        val isNewPresentation = (cardGone || key != lastCountedKey) && !sameHeldCardName
        if (!isNewPresentation) return false   // same card still held: one copy, not two
        if (!gate.accept(key)) return false    // debounce
        // Write first. If onAccepted throws, nothing here has moved yet.
        onAccepted(resolvedIdentity)
        cardGone = false
        lastCountedKey = key
        lastCountedNameNorm = resolvedNameNorm
        lastIdentity = resolvedIdentity
        acceptedCount++
        sessionCounts[key] = (sessionCounts[key] ?: 0) + 1
        return true
    }

    private fun stageRank(stage: Stage): Int = when (stage) {
        Stage.SET_NUMBER -> 0
        Stage.FUZZY_NAME_SET -> 1
        Stage.FUZZY_NAME -> 2
    }

    /** Undo hook (depth seam): step the session counter back one; re-presenting counts again. */
    fun uncount() {
        if (acceptedCount > 0) acceptedCount--
        cardGone = true
    }

    /** Start a clean session count (the LIMPAR button). */
    fun clear() {
        acceptedCount = 0
        lastIdentity = null
        sessionCounts.clear()
        gate.reset()
        lastCountedKey = null
        lastCountedNameNorm = null
        missStreak = 0
        cardGone = true
        pending = null
    }
}
