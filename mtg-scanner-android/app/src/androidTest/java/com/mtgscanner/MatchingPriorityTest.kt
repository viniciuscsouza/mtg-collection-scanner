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
        // Set codes can START with a digit (4bb, 7ed, 2x2): a regex that only accepts
        // letter-led tokens silently loses every one of these exact matches.
        val lines = listOf(
            footer("4BB EN 266"),
        )
        val identity = engine.matchFooter(lines)
        assertNotNull(identity)
        assertEquals(Stage.SET_NUMBER, identity!!.stage)
        assertEquals("4bb", identity.card.setCode)
    }
}
