package com.mtgscanner.match

/**
 * Name normalization shared by the catalog builder (Python) and the matcher (Kotlin).
 * Rule: lowercase, strip accents, keep letters/digits/space, collapse spaces.
 * If this drifts from build_catalog.py, every fuzzy match silently fails.
 */
object TextNorm {

    fun name(s: String): String {
        val lower = decompose(s.lowercase())
        val sb = StringBuilder(lower.length)
        for (ch in lower) {
            when {
                ch.isDigit() || (ch in 'a'..'z') -> sb.append(ch)
                else -> sb.append(' ')
            }
        }
        return sb.toString().trim().replace(Regex("\\s+"), " ")
    }

    fun number(s: String): String =
        s.trim().lowercase()
            .replace(Regex("[★†☆*]+"), "")
            .replaceFirst(Regex("^0+(\\d)"), "$1")

    /** NFD normalize and drop combining marks (accents). */
    private fun decompose(s: String): String {
        val decomposed = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
        val sb = StringBuilder(decomposed.length)
        for (ch in decomposed) {
            if (Character.getType(ch).toInt() != Character.NON_SPACING_MARK.toInt() &&
                Character.getType(ch).toInt() != Character.COMBINING_SPACING_MARK.toInt() &&
                Character.getType(ch).toInt() != Character.ENCLOSING_MARK.toInt()
            ) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }
}
