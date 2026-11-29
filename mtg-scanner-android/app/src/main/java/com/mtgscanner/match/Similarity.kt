package com.mtgscanner.match

/** Tiny string similarity helpers (the "implementação própria leve" the brief allows). */
object Similarity {

    /** Sørensen–Dice coefficient over character bigrams, 0.0..1.0. */
    fun diceCoefficient(a: String, b: String): Double {
        if (a == b) return 1.0
        if (a.length < 2 || b.length < 2) return 0.0
        val grams = HashMap<String, Int>(a.length)
        for (i in 0 until a.length - 1) {
            val g = a.substring(i, i + 2)
            grams[g] = (grams[g] ?: 0) + 1
        }
        var hits = 0
        for (i in 0 until b.length - 1) {
            val g = b.substring(i, i + 2)
            val c = grams[g] ?: 0
            if (c > 0) {
                hits++
                grams[g] = c - 1
            }
        }
        return 2.0 * hits / (a.length - 1 + b.length - 1)
    }

    /**
     * Word-aware score used for name matching: a name whose words are all present in order
     * scores high even when OCR drops a middle word (the common real failure).
     */
    fun nameScore(queryNorm: String, candidateNorm: String): Double {
        val exact = diceCoefficient(queryNorm, candidateNorm)
        val qWords = queryNorm.split(' ').filter { it.isNotEmpty() }
        val cWords = candidateNorm.split(' ').filter { it.isNotEmpty() }
        if (qWords.isEmpty() || cWords.isEmpty()) return exact
        var matched = 0
        var ci = 0
        for (qw in qWords) {
            while (ci < cWords.size && !wordMatches(qw, cWords[ci])) ci++
            if (ci < cWords.size) {
                matched++
                ci++
            }
        }
        val wordRatio = matched.toDouble() / maxOf(qWords.size, cWords.size)
        return 0.4 * exact + 0.6 * wordRatio
    }

    private fun wordMatches(q: String, c: String): Boolean =
        q == c || q.length >= 4 && (c.startsWith(q) || q.startsWith(c) || diceCoefficient(q, c) >= 0.75)
}
