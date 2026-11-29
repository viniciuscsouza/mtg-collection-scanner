package com.mtgscanner.match

import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.catalog.CatalogCard
import kotlin.math.max

/** A resolved scan result. [stage] says which matcher tier won. */
data class CardIdentity(
    val card: CatalogCard,
    val stage: Stage,
    val score: Double,
    /** Extra candidates that tied, if any (used by the UI to disambiguate). */
    val rivals: List<CatalogCard> = emptyList(),
)

enum class Stage { SET_NUMBER, FUZZY_NAME_SET, FUZZY_NAME }

/** A parsed OCR line with its position in the analyzed frame, normalized 0..1 in both axes. */
data class OcrLine(val text: String, val top: Float, val bottom: Float, val height: Float)

/**
 * Three-stage matcher, in the priority order fixed by the brief:
 *  1. exact (set_code + collector_number) read from the footer line
 *  2. fuzzy name + set, when the set code was readable but the number was not
 *  3. fuzzy name only (slowest, last resort)
 * An exact footer hit always wins, even when a fuzzy name scores higher.
 */
class MatchingEngine(private val store: CatalogStore) {

    private val numberToken = Regex("""(?i)\b(\d{1,4}[a-z]?)\b""")
    private val setToken = Regex("""\b([A-Z][A-Z0-9]{1,4})\b""")
    private val noiseSetTokens = setOf("EN", "DE", "FR", "IT", "ES", "PT", "JA", "KO", "RU", "ZH", "PL", "UK", "TM", "WOTC", "MTG", "LP", "OP", "ED", "R", "M", "C", "U", "L", "A")

    /** Stage 1 candidate pairs from footer lines: (setCode, numberNorm) in reading order. */
    fun numberPairsFromFooter(lines: List<OcrLine>): List<Pair<String, String>> {
        val pairs = ArrayList<Pair<String, String>>()
        for (line in lines) {
            val numbers = numberToken.findAll(line.text).map { it.groupValues[1] }.toList()
            val sets = setToken.findAll(line.text.uppercase())
                .map { it.groupValues[1] }
                .filter { it !in noiseSetTokens && it.any { c -> c.isDigit() } || it.length in 2..4 }
                .filter { it !in noiseSetTokens }
                .toList()
            for (s in sets) {
                for (n in numbers) {
                    pairs += s.lowercase() to TextNorm.number(n)
                }
            }
        }
        return pairs
    }

    /** Best name-looking line: topmost text line (card names live in the header). */
    fun nameLine(lines: List<OcrLine>): String? =
        lines.filter { it.top < 0.45f && it.text.isNotBlank() }
            .minByOrNull { it.top }
            ?.text

    fun matchFooter(lines: List<OcrLine>): CardIdentity? {
        for ((set, number) in numberPairsFromFooter(lines)) {
            val hits = store.exactByNumber(set, number)
            if (hits.isNotEmpty()) {
                val base = hits.first { !it.isVariant } ?: hits.first()
                val rivals = hits.filter { it != base }
                return CardIdentity(base, Stage.SET_NUMBER, 1.0, rivals)
            }
        }
        return null
    }

    fun matchNameWithSet(lines: List<OcrLine>, setHint: String?): CardIdentity? {
        val name = nameLine(lines) ?: return null
        return fuzzyName(name, requireSet = setHint)
    }

    fun matchNameOnly(lines: List<OcrLine>): CardIdentity? {
        val name = nameLine(lines) ?: return null
        return fuzzyName(name, requireSet = null)
    }

    private fun fuzzyName(rawName: String, requireSet: String?): CardIdentity? {
        val norm = TextNorm.name(rawName)
        if (norm.isBlank()) return null
        store.byExactNormalizedName(norm).let { hits ->
            val picked = if (requireSet != null) hits.filter { it.setCode == requireSet } else hits
            if (picked.isNotEmpty()) {
                val base = picked.first { !it.isVariant } ?: picked.first()
                return CardIdentity(base, if (requireSet != null) Stage.FUZZY_NAME_SET else Stage.FUZZY_NAME, 1.0)
            }
        }
        val words = norm.split(' ')
        val candidates = store.namePrefixCandidates(words.first(), limit = 300) +
            store.firstWordCandidates(words.first(), limit = 400)
        val seen = HashSet<Long>()
        var best: CardIdentity? = null
        for (c in candidates) {
            if (!seen.add(c.id)) continue
            if (requireSet != null && c.setCode != requireSet) continue
            val candNorm = TextNorm.name(c.name)
            val score = Similarity.nameScore(norm, candNorm)
            if (score > (best?.score ?: 0.66)) {
                best = CardIdentity(c, if (requireSet != null) Stage.FUZZY_NAME_SET else Stage.FUZZY_NAME, score)
            }
        }
        return best
    }

    /** Full pipeline order from the brief. */
    fun match(lines: List<OcrLine>, setHint: String?): CardIdentity? {
        matchFooter(lines)?.let { return it }
        if (setHint != null) {
            matchNameWithSet(lines, setHint)?.let { return it }
        }
        return matchNameOnly(lines)
    }
}
