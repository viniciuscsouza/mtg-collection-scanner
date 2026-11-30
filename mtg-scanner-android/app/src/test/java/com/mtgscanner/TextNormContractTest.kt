package com.mtgscanner

import com.mtgscanner.match.Similarity
import com.mtgscanner.match.TextNorm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The Python catalog builder normalizes name_norm and number_norm with one rule set.
 * The Kotlin matcher must agree exactly, or every fuzzy query silently misses. These
 * vectors mirror build_catalog.py: change one, change the other, run both test suites.
 */
class TextNormContractTest {

    @Test
    fun `accents and punctuation fold the same as the python builder`() {
        assertEquals("gideon black king", TextNorm.name("Gideon, Black King"))
        assertEquals("anzote threat", TextNorm.name("Anzotë, Threat"))
        assertEquals("joe bloe jr", TextNorm.name("Jöë Blöé, Jr."))
        assertEquals(
            "delver of secrets incomplete golem",
            TextNorm.name("Delver of Secrets   //  Incomplete Golem"),
        )
    }

    @Test
    fun `leading zeros drop but letters stay`() {
        assertEquals("237", TextNorm.number("0237"))
        assertEquals("1", TextNorm.number("1"))
        assertEquals("147a", TextNorm.number("0147A"))
        assertEquals("213", TextNorm.number("0213★"))
    }

    @Test
    fun `fuzzy scores the OCR-typical failure shapes`() {
        // dropped middle word, wrong case, trailing garbage
        assertTrue(Similarity.nameScore("dack duplicate", "dack's duplicate") > 0.6)
        assertTrue(Similarity.nameScore("lightning bolt", "lightning bolt") >= 0.99)
        assertTrue(Similarity.nameScore("angelfe dagy", "ancestral recall") < 0.6)
    }
}
