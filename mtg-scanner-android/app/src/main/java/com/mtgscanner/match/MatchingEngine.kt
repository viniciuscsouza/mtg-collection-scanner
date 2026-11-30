package com.mtgscanner.match

import com.mtgscanner.catalog.CatalogCard
import com.mtgscanner.catalog.CatalogStore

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
data class OcrLine(
    val text: String,
    val top: Float,
    val bottom: Float,
    val height: Float,
    val left: Float = 0f,
    val right: Float = 1f,
)

/**
 * Multi-stage matcher prioritizing exact footer resolution:
 *  1. exact (set_code + collector_number) read from the footer line
 *  2. name + collector_number (disambiguates 96% of sets when set code is missing/pre-M15)
 *  3. fuzzy name + set, when the set code was readable but the number was not
 *  4. fuzzy name only (slowest, last resort)
 * An exact footer hit always wins, even when a fuzzy name scores higher.
 */
class MatchingEngine(private val store: CatalogStore) {

    private val numberToken = Regex("""(?i)\b(\d{1,4}[a-z]?)\b""")
    private val slashNumber = Regex("""(?<!\d)0*(\d{1,4}[a-z]?)\s*/\s*(\d{2,5})(?=[a-z★†☆*\s]|$)""", RegexOption.IGNORE_CASE)
    private val rarityNumber = Regex("""(?i)\b(?:[CURML]\s*0(\d{3}[a-z]?)|[CURML]\s+(\d{1,4}[a-z]?)|[0O](\d{3}[a-z]?)|(\d{4}[a-z]?)\s+[CURML])\b""")
    private val powerToken = Regex("""(?<!\d)\d{1,2}\s*/\s*\d{1,2}(?!\d)""")
    private val copyrightYear = Regex("""(?:©|\(C\)|TM|\b\d{4}\s*[-–])\s*(?:199\d|20[0-3]\d)\b|\b(?:199\d|20[0-3]\d)\s*(?=WIZARDS)""", RegexOption.IGNORE_CASE)
    private val setToken = Regex("""\b([A-Z][A-Z0-9]{1,5}|[0-9]{1,2}[A-Z][A-Z0-9]{0,4})\b""")
    private val setNextToLang = Regex(
        """\b([A-Z][A-Z0-9]{1,5}|[0-9]{1,2}[A-Z][A-Z0-9]{0,4})\b[\s•·.\-*:|]+(?=(?:EN|DE|FR|IT|ES|SP|PT|JA|JP|KO|KR|ZHS|ZHT|CS|CT|RU|PL|UK|UA)\b)""",
    )
    private val gluedSetLang = Regex("""\b([A-Z0-9]{3})(EN|PT|DE|FR|IT|ES|SP|JA|JP|KO|KR|RU)\b""")

    // All lowercase because extracted set tokens are lowercased before filtering.
    private val noiseSetTokens = setOf(
        "en", "de", "fr", "it", "es", "sp", "pt", "ja", "jp", "ko", "kr", "ru",
        "zh", "zhs", "zht", "cs", "ct", "pl", "uk", "ua", "th", "tm", "wotc", "mtg",
        "lp", "op", "ed", "r", "m", "c", "u", "l", "a", "s", "b", "inc", "llc", "ltd",
        "art", "the", "of", "and", "digital", "all", "rights", "reserved", "wizards",
        "coast", "printed", "illus",
    )

    private val langTokens = mapOf(
        "EN" to "en", "DE" to "de", "FR" to "fr", "IT" to "it",
        "ES" to "es", "SP" to "es", "PT" to "pt",
        "JA" to "ja", "JP" to "ja", "KO" to "ko", "KR" to "ko",
        "ZHS" to "zhs", "CS" to "zhs", "ZHT" to "zht", "CT" to "zht",
        "RU" to "ru", "PL" to "pl", "UK" to "uk", "UA" to "ua",
    )

    /**
     * Extract ordered collector number candidates from footer lines, bottom-most lines first:
     * 1) N/TOTAL collector prints (excluding P/T like 12/12 or 0/13)
     * 2) Modern 2023+ rarity-prefixed or zero-padded collector prints (R 0147, C 0042, 0147)
     * 3) Remaining plain number tokens after P/T and copyright-year stripping.
     */
    fun numbersFromFooter(lines: List<OcrLine>): List<String> {
        if (lines.isEmpty()) return emptyList()
        val joined = lines.sortedByDescending { it.bottom }.joinToString(" ") { it.text.uppercase() }
        val (strongNumbers, plainNumbers) = extractFooterNumbers(joined)
        return (strongNumbers + plainNumbers).distinct()
    }

    private fun extractFooterNumbers(joinedUpper: String): Pair<List<String>, List<String>> {
        val slashNumbers = slashNumber.findAll(joinedUpper)
            .mapNotNull { m ->
                val numStr = m.groupValues[1]
                val numDigits = numStr.takeWhile { it.isDigit() }.toIntOrNull()
                val totalInt = m.groupValues[2].toIntOrNull()
                if (totalInt != null && totalInt <= 20 && (numDigits == totalInt || numDigits == 0 || totalInt <= 15)) {
                    null
                } else {
                    TextNorm.number(numStr)
                }
            }
            .distinct()
            .toList()

        val cleanedForPlain = joinedUpper
            .replace(powerToken, " ")
            .replace(copyrightYear, " ")

        val rarityNumbers = rarityNumber.findAll(cleanedForPlain)
            .mapNotNull { m ->
                val raw = m.groupValues[1]
                    .ifEmpty { m.groupValues[2] }
                    .ifEmpty { m.groupValues[3] }
                    .ifEmpty { m.groupValues[4] }
                if (raw.isBlank()) null else TextNorm.number(raw)
            }
            .distinct()
            .toList()

        val plainNumbers = numberToken.findAll(cleanedForPlain)
            .map { TextNorm.number(it.groupValues[1]) }
            .distinct()
            .toList()

        return (slashNumbers + rarityNumbers).distinct() to plainNumbers
    }

    /**
     * Candidate (setCode, numberNorm) pairs for the footer block, strongest first.
     */
    fun numberPairsFromFooter(lines: List<OcrLine>): List<Pair<String, String>> {
        if (lines.isEmpty()) return emptyList()
        val orderedLines = lines.sortedByDescending { it.bottom }
        val joined = orderedLines.joinToString(" ") { it.text.uppercase() }
        val (strongNumbers, plainNumbers) = extractFooterNumbers(joined)
        val numbers = (strongNumbers + plainNumbers).distinct()
        if (numbers.isEmpty()) return emptyList()

        val adjacentSets = (
            setNextToLang.findAll(joined).map { it.groupValues[1].lowercase() } +
                gluedSetLang.findAll(joined).map { it.groupValues[1].lowercase() }
            )
            .filter { it !in noiseSetTokens }
            .distinct()
            .filter { store.setExists(it) }
            .toList()

        val sets = (
            adjacentSets +
                setToken.findAll(joined)
                    .map { it.groupValues[1].lowercase() }
                    .filter { it !in noiseSetTokens && it.any { c -> c.isLetter() } }
                    .distinct()
                    .filter { store.setExists(it) }
            ).distinct()

        val pairs = ArrayList<Pair<String, String>>(64)
        for (s in adjacentSets) {
            for (n in numbers) pairs += s to n
        }
        val otherSets = sets.filter { it !in adjacentSets }
        for (s in otherSets) {
            for (n in strongNumbers) pairs += s to n
        }
        for (s in otherSets) {
            for (n in plainNumbers.filter { it !in strongNumbers }) {
                pairs += s to n
                if (pairs.size > 90) return pairs
            }
        }
        return pairs
    }

    /** Set code printed next to the language token in the footer ("C17 EN"), if any. */
    fun setHintFromFooter(lines: List<OcrLine>): String? {
        if (lines.isEmpty()) return null
        val joined = lines.sortedByDescending { it.bottom }.joinToString(" ") { it.text.uppercase() }
        return (
            setNextToLang.findAll(joined).map { it.groupValues[1].lowercase() } +
                gluedSetLang.findAll(joined).map { it.groupValues[1].lowercase() }
            )
            .filter { it !in noiseSetTokens }
            .firstOrNull { store.setExists(it) }
    }

    /** Candidate header lines ordered with letter-rich lines first, top-to-bottom. */
    fun headerCandidates(lines: List<OcrLine>): List<String> =
        lines.filter { it.top < 0.50f && it.text.isNotBlank() }
            .sortedWith(
                compareBy<OcrLine> { it.text.count { c -> c.isLetter() } < 2 }
                    .thenBy { it.top },
            )
            .map { it.text }
            .take(2)

    /** Best name-looking line: topmost letter-bearing line in the card header. */
    fun nameLine(lines: List<OcrLine>): String? = headerCandidates(lines).firstOrNull()

    fun matchFooter(lines: List<OcrLine>, headerHint: String? = null): CardIdentity? {
        val pairs = numberPairsFromFooter(lines)
        if (pairs.isEmpty()) return null
        val preferredLang = preferredLangFromFooter(lines)
        val hintNorm = headerHint?.let { TextNorm.name(it) }?.takeIf { it.length >= 3 }

        var firstIdentity: CardIdentity? = null
        for ((set, number) in pairs) {
            val hits = store.exactByNumber(set, number)
            if (hits.isNotEmpty()) {
                val ordered = orderFooterHits(hits, preferredLang)
                val candidate = CardIdentity(ordered.first(), Stage.SET_NUMBER, 1.0, ordered.drop(1))
                if (firstIdentity == null) firstIdentity = candidate
                if (hintNorm == null) return candidate
                val matchesHeader = ordered.any { bestNameScore(hintNorm, it) >= 0.45 }
                if (matchesHeader) return candidate
            }
        }
        return firstIdentity
    }

    private fun orderFooterHits(hits: List<CatalogCard>, preferredLang: String?): List<CatalogCard> =
        hits.sortedWith(
            compareBy<CatalogCard> { it.isVariant }
                .thenBy { it.isPromo }
                .thenBy { preferredLang == null || it.lang != preferredLang }
                .thenBy { it.lang != "en" }
                .thenBy { it.id },
        )

    private fun preferredLangFromFooter(lines: List<OcrLine>): String? {
        val joined = lines.sortedByDescending { it.bottom }.joinToString(" ") { it.text.uppercase() }
        // Prefer the language token sitting right after a known set token.
        val setPlusLang = Regex(
            """\b([A-Z][A-Z0-9]{1,5}|[0-9]{1,2}[A-Z][A-Z0-9]{0,4})\b[\s•·.\-*:|]*(EN|DE|FR|IT|ES|SP|PT|JA|JP|KO|KR|ZHS|ZHT|CS|CT|RU|PL|UK|UA)\b""",
        )
        for (m in setPlusLang.findAll(joined)) {
            val s = m.groupValues[1].lowercase()
            if (s !in noiseSetTokens && store.setExists(s)) {
                langTokens[m.groupValues[2]]?.let { return it }
            }
        }
        for ((token, lang) in langTokens) {
            if (Regex("\\b$token\\b").containsMatchIn(joined)) return lang
        }
        return null
    }

    /**
     * Fallback stage between footer and name-only: uses header name + footer collector number.
     * Across the catalog, (name_norm, number_norm) uniquely identifies the set 96% of the time,
     * covering pre-M15 cards (1998-2014) and frames where the 3-letter set code failed OCR.
     */
    fun matchNameWithNumber(allLines: List<OcrLine>, footerLines: List<OcrLine>): CardIdentity? {
        val numbers = numbersFromFooter(footerLines)
        if (numbers.isEmpty()) return null
        val preferredLang = preferredLangFromFooter(footerLines)
        val headers = headerCandidates(allLines)
        for (rawName in headers) {
            val norm = TextNorm.name(rawName)
            if (norm.length < 3) continue
            for (num in numbers) {
                val exactHits = store.byNameAndNumber(norm, num)
                if (exactHits.isNotEmpty()) {
                    val ordered = orderFooterHits(exactHits, preferredLang)
                    return CardIdentity(ordered.first(), Stage.FUZZY_NAME_SET, 0.99, ordered.drop(1))
                }
            }
            var bestCard: CatalogCard? = null
            var bestScore = 0.68
            for (num in numbers.take(4)) {
                val numHits = store.byCollectorNumber(num, limit = 600)
                for (c in numHits) {
                    var score = bestNameScore(norm, c)
                    if (!c.preferredIdentity) score -= 0.02
                    if (preferredLang != null && c.lang == preferredLang) score += 0.01
                    if (score > bestScore) {
                        bestScore = score
                        bestCard = c
                    }
                }
            }
            if (bestCard != null) {
                return CardIdentity(bestCard, Stage.FUZZY_NAME_SET, bestScore.coerceAtMost(0.99))
            }
        }
        return null
    }

    fun matchNameWithSet(lines: List<OcrLine>, setHint: String?): CardIdentity? {
        for (name in headerCandidates(lines)) {
            fuzzyName(name, requireSet = setHint)?.let { return it }
        }
        return null
    }

    fun matchNameOnly(lines: List<OcrLine>): CardIdentity? {
        for (name in headerCandidates(lines)) {
            fuzzyName(name, requireSet = null)?.let { return it }
        }
        return null
    }

    private fun fuzzyName(rawName: String, requireSet: String?): CardIdentity? {
        val norm = TextNorm.name(rawName)
        if (norm.isBlank()) return null
        store.byExactNormalizedName(norm).let { hits ->
            val picked = (if (requireSet != null) hits.filter { it.setCode == requireSet } else hits)
                .sortedWith(
                    compareBy<CatalogCard> { !it.preferredIdentity }
                        .thenBy { it.isVariant }
                        .thenBy { it.isPromo }
                        .thenBy { it.id },
                )
            if (picked.isNotEmpty()) {
                return CardIdentity(
                    picked.first(),
                    if (requireSet != null) Stage.FUZZY_NAME_SET else Stage.FUZZY_NAME,
                    1.0,
                )
            }
        }

        if (requireSet != null) {
            val rows = store.setRows(requireSet)
            var best: CardIdentity? = null
            for (c in rows) {
                var score = bestNameScore(norm, c)
                if (!c.preferredIdentity) score -= 0.02
                if (score > (best?.score ?: 0.66)) {
                    best = CardIdentity(c, Stage.FUZZY_NAME_SET, score)
                }
            }
            for ((aliasNorm, card) in store.setAliasPairs(requireSet)) {
                var score = Similarity.nameScore(norm, aliasNorm)
                if (!card.preferredIdentity) score -= 0.02
                if (score > (best?.score ?: 0.66)) {
                    best = CardIdentity(card, Stage.FUZZY_NAME_SET, score)
                }
            }
            return best
        }

        val words = norm.split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return null
        val candidates = ArrayList<CatalogCard>()
        if (words.size >= 2) {
            candidates += store.namePrefixCandidates("${words[0]} ${words[1]}", limit = 200)
        }
        candidates += store.firstWordCandidates(words[0], limit = 600)
        if (candidates.isEmpty() && words[0].length >= 4) {
            candidates += store.firstWordCandidates(words[0].take(3), limit = 600)
        }
        if (candidates.isEmpty() && words.size >= 2 && words[1].length >= 4) {
            candidates += store.firstWordCandidates(words[1], limit = 400)
        }

        val seen = HashSet<Long>()
        var best: CardIdentity? = null
        for (c in candidates) {
            if (!seen.add(c.id)) continue
            var score = bestNameScore(norm, c)
            if (!c.preferredIdentity) score -= 0.02
            if (score > (best?.score ?: 0.66)) {
                best = CardIdentity(c, Stage.FUZZY_NAME, score)
            }
        }
        if (best != null) {
            val canonical = store.byExactNormalizedName(TextNorm.name(best.card.name))
                .sortedWith(
                    compareBy<CatalogCard> { !it.preferredIdentity }
                        .thenBy { it.isVariant }
                        .thenBy { it.isPromo }
                        .thenBy { it.id },
                )
                .firstOrNull()
            if (canonical != null) {
                return best.copy(card = canonical)
            }
        }
        return best
    }

    private fun bestNameScore(queryNorm: String, card: CatalogCard): Double {
        val full = Similarity.nameScore(queryNorm, TextNorm.name(card.name))
        if (!card.name.contains(" // ")) return full
        val front = Similarity.nameScore(queryNorm, TextNorm.name(card.name.substringBefore(" // ")))
        val back = Similarity.nameScore(queryNorm, TextNorm.name(card.name.substringAfter(" // ")))
        return maxOf(full, front, back)
    }

    /** Full pipeline order: footer set+number, name+number, name+set, name-only. */
    fun match(lines: List<OcrLine>, setHint: String?): CardIdentity? {
        val hint = nameLine(lines)
        matchFooter(lines, hint)?.let { return it }
        matchNameWithNumber(lines, lines)?.let { return it }
        if (setHint != null) {
            matchNameWithSet(lines, setHint)?.let { return it }
        }
        return matchNameOnly(lines)
    }
}
