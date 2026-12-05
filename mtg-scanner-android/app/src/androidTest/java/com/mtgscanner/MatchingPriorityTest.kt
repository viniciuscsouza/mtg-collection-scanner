package com.mtgscanner

import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.match.OcrLine
import com.mtgscanner.match.Stage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The matcher's priority rules against the real catalog, with synthetic OCR lines so the
 * behaviour is deterministic: an exact footer must always win over a name, and a name may
 * only be used through the set hint when the footer gave a set. These are the properties
 * the ledger calls preconditions and invariants of the matching block.
 */
@RunWith(AndroidJUnit4::class)
class MatchingPriorityTest {

    private lateinit var db: SQLiteDatabase
    private lateinit var store: CatalogStore
    private lateinit var engine: MatchingEngine

    @Before
    fun setUp() {
        val path = InstrumentationRegistry.getArguments().getString("catalog")
            ?: "/data/local/tmp/mtgtest/catalog.db"
        val file = File(path)
        assertTrue("catalog missing at $path (run scripts/push-core-test-data.sh)", file.exists())
        db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        store = CatalogStore(db)
        engine = MatchingEngine(store)
    }

    @After
    fun tearDown() = db.close()

    private fun footer(text: String) = OcrLine(text, top = 0.93f, bottom = 0.97f, height = 0.04f)
    private fun header(text: String) = OcrLine(text, top = 0.05f, bottom = 0.10f, height = 0.05f)

    @Test
    fun exactFooterWinsEvenWhenHeaderReadsADifferentCard() {
        val lines = listOf(
            header("Zorrok Panflute // Ligning Bole"),
            footer("M14 EN 237"),
        )
        val identity = engine.match(lines, setHint = null)
        assertNotNull(identity)
        assertEquals(Stage.SET_NUMBER, identity!!.stage)
        assertEquals("m14", identity.card.setCode)
        assertEquals("237", com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
    }

    @Test
    fun footerSetWithoutNumberFallsToFuzzyNameWithSetHint() {
        // "ounterspell" is a head-mangled read no prefix lookup can find (real row: dmr 45
        // Counterspell, verified in the shipped catalog). With the set known the matcher
        // compares that set's rows instead - this is what saves real footer misses.
        val lines = listOf(
            header("ounterspell"),
            footer("DMR EN"),
        )
        val hint = engine.setHintFromFooter(listOf(footer("DMR EN")))
        assertEquals("dmr", hint)
        val identity = engine.match(lines, hint)
        assertNotNull(identity)
        assertEquals(Stage.FUZZY_NAME_SET, identity!!.stage)
        assertEquals("dmr", identity.card.setCode)
        assertEquals("Counterspell", identity.card.name)
    }

    @Test
    fun garbageFooterNeverInventsAMatch() {
        val identity = engine.matchFooter(listOf(footer("TM & (C) 2999 WIZARDS OF THE COAST INC")))
        assertEquals(null, identity)
    }

    @Test
    fun garbageHeaderNeverInventsAMatch() {
        assertEquals(null, engine.matchNameOnly(listOf(header("xqzjv blorf"))))
    }

    @Test
    fun powerToughnessInFooterCannotPairToWrongCard() {
        // Real risk from the core stage: "4/4" near "C17" must not resolve to C17 card 4
        // unless that row exists for THIS number printed in that shape. The number 206/309
        // style pattern is what identifies the collector.
        val lines = listOf(
            header("Bloodhusk Ritualist"),
            footer("101/309 U"),
            footer("C17 EN"),
            footer("2/2"),
        )
        val identity = engine.matchFooter(lines)
        assertNotNull(identity)
        assertEquals("c17", identity!!.card.setCode)
        assertEquals("101", com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
    }

    @Test
    fun digitLedSetCodeInFooterIsParsed() {
        // Set codes can START with one or two digits (4bb, 7ed, 2x2, 10e, 40k): a regex that
        // rejects digit-led tokens silently loses every one of these exact matches.
        for ((footerText, expectedSet, expectedNum) in listOf(
            Triple("4BB EN 266", "4bb", "266"),
            Triple("10E EN 1", "10e", "1"),
            Triple("40K EN 1", "40k", "1"),
        )) {
            val identity = engine.matchFooter(listOf(footer(footerText)))
            assertNotNull("expected match for $footerText", identity)
            assertEquals(Stage.SET_NUMBER, identity!!.stage)
            assertEquals(expectedSet, identity.card.setCode)
            assertEquals(expectedNum, com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
        }
    }

    @Test
    fun copyrightAllRightsReservedDoesNotMatchAlliances() {
        val identity = engine.matchFooter(listOf(footer("TM & (C) 1993-2003 WIZARDS OF THE COAST INC ALL RIGHTS RESERVED 101/350")))
        assertEquals(null, identity)
    }

    @Test
    fun compactSlashCollectorAndTwoDigitPowerToughnessWork() {
        // 101/309U without space before rarity must parse; 12/12 P/T must NOT hijack collector number.
        val lines = listOf(
            footer("101/309U"),
            footer("C17 EN"),
            footer("12/12"),
        )
        val identity = engine.matchFooter(lines)
        assertNotNull(identity)
        assertEquals("c17", identity!!.card.setCode)
        assertEquals("101", com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
    }

    @Test
    fun modernRarityPrefixedFooterBeatsRulesBoxNumbers() {
        val lines = listOf(
            header("Archon of the Wild Rose"),
            OcrLine("1/1 flying creatures", top = 0.78f, bottom = 0.82f, height = 0.04f),
            footer("R 0001"),
            footer("WOE · EN"),
        )
        val identity = engine.matchFooter(lines, engine.nameLine(lines))
        assertNotNull(identity)
        assertEquals(Stage.SET_NUMBER, identity!!.stage)
        assertEquals("woe", identity.card.setCode)
        assertEquals("1", com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
    }

    @Test
    fun namePlusNumberResolvesSetWhenSetCodeIsMissing() {
        // Pre-M15 card (or failed set OCR): header has name, footer has collector number only.
        val lines = listOf(
            header("Lightning Bolt"),
            footer("149/249 C"),
        )
        val identity = engine.match(lines, setHint = null)
        assertNotNull(identity)
        assertEquals("Lightning Bolt", identity!!.card.name)
        assertEquals("m11", identity.card.setCode)
        assertEquals("149", com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber))
    }

    @Test
    fun portugueseAndDoubleFacedAliasesResolve() {
        val pt = engine.match(listOf(header("Contramágica"), footer("DMR · PT 45")), setHint = "dmr")
        assertNotNull(pt)
        assertEquals("Counterspell", pt!!.card.name)
        assertEquals("pt", pt.card.lang)

        val ptNameOnly = engine.matchNameOnly(listOf(header("Anel Solar")))
        assertNotNull(ptNameOnly)
        assertEquals("Sol Ring", ptNameOnly!!.card.name)

        val dfcFront = engine.matchNameOnly(listOf(header("Delver of Secrets")))
        assertNotNull(dfcFront)
        assertTrue(dfcFront!!.card.name.startsWith("Delver of Secrets"))
    }
}
