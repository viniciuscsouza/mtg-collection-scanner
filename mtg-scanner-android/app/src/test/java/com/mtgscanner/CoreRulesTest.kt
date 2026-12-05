package com.mtgscanner

import com.mtgscanner.catalog.CatalogCard
import com.mtgscanner.data.collection.CollectionItem
import com.mtgscanner.domain.export.ExportWriters
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.Stage
import com.mtgscanner.scan.CooldownGate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * JVM tests for the pure core of the must-not-break chain: cooldown, counting and export.
 * Clocks are injected; nothing sleeps and nothing touches Android.
 */
class CoreRulesTest {

    private fun item(
        id: Long,
        name: String,
        set: String,
        number: String,
        qty: Int,
        finish: String = "nonfoil",
        lang: String = "en",
    ) = CollectionItem(
        id = id,
        cardId = id,
        scryfallId = "sf-$id",
        name = name,
        setCode = set,
        collectorNumber = number,
        language = lang,
        finish = finish,
        quantity = qty,
        addedAt = 0,
    )

    // --- CooldownGate: the brief's 600-900ms rule, with a fake clock ---

    @Test
    fun stillCardCountsOnceAndReappearsOnlyAfterTheCardLeaves() {
        var now = 0L
        val gate = CooldownGate(750, { now })
        val session = com.mtgscanner.scan.ScanSession(gate, requiredMisses = 4, onAccepted = {})
        fun bolt() = CardIdentity(
            CatalogCard(1, "sf-bolt", "Lightning Bolt", "m14", "237", "en", "common", "nonfoil", false, false),
            Stage.SET_NUMBER, 1.0,
        )
        kotlinx.coroutines.runBlocking {
            // hold one card: it is confirmed once and never again
            repeat(12) { now += 900; session.submit(bolt()) }
            assertEquals("one still card is one copy", 1, session.acceptedCount)
            // lift it (frames with no text), then present a second copy: two frames confirm it
            repeat(4) { session.noteMiss() }
            assertFalse(session.submit(bolt()))   // sighting 1 is never a count
            assertTrue(session.submit(bolt()))    // consecutive same sighting confirms
            assertEquals(2, session.acceptedCount)
        }
    }

    @Test
    fun `same card inside window is rejected once`() {
        var now = 0L
        val gate = CooldownGate(750, { now })
        assertTrue(gate.accept("bolt"))
        now = 700
        assertFalse("repeat inside 750ms must not count", gate.accept("bolt"))
        now = 760
        assertTrue("repeat after window must count", gate.accept("bolt"))
    }

    @Test
    fun `different card is never blocked by another card cooldown`() {
        var now = 0L
        val gate = CooldownGate(750, { now })
        assertTrue(gate.accept("bolt"))
        now = 10
        assertTrue("second card 10ms later must count", gate.accept("counterspell"))
        assertFalse("and the first one is still in cooldown", gate.accept("bolt"))
    }

    @Test
    fun `window boundary is exact`() {
        var now = 0L
        val gate = CooldownGate(750, { now })
        gate.accept("a")
        now = 749
        assertFalse(gate.accept("a"))
        now = 750
        assertTrue(gate.accept("a"))
    }

    @Test
    fun `held card oscillating between name-only and set-number neither double-counts nor locks wrong set`() {
        var now = 0L
        val gate = CooldownGate(750, { now })
        val accepted = ArrayList<CardIdentity>()
        val session = com.mtgscanner.scan.ScanSession(
            gate = gate,
            requiredMisses = 4,
            clock = { now },
            onAccepted = { accepted += it },
        )
        val fuzzyBolt = CardIdentity(
            CatalogCard(1, "sf-bolt-fdc", "Lightning Bolt", "fdc", "163", "en", "common", "nonfoil", false, false),
            Stage.FUZZY_NAME, 1.0,
        )
        val exactBolt = CardIdentity(
            CatalogCard(2, "sf-bolt-m11", "Lightning Bolt", "m11", "149", "en", "common", "nonfoil", false, false),
            Stage.SET_NUMBER, 1.0,
        )
        kotlinx.coroutines.runBlocking {
            // Frame 1 reads title only (FUZZY_NAME); Frame 2 focuses footer (SET_NUMBER).
            // Session must confirm ONCE using the higher-precision SET_NUMBER identity.
            assertFalse(session.submit(fuzzyBolt))
            now += 400
            assertTrue(session.submit(exactBolt))
            assertEquals(1, session.acceptedCount)
            assertEquals("m11", accepted.single().card.setCode)

            // Frame 3 & 4 while card is still held (!cardGone) oscillate back to fuzzyBolt:
            // must NOT count as a second physical copy.
            now += 800
            assertFalse(session.submit(fuzzyBolt))
            now += 400
            assertFalse(session.submit(fuzzyBolt))
            assertEquals(1, session.acceptedCount)
        }
    }

    @Test
    fun `readable but unmatched frames break the presence gap`() {
        var now = 0L
        val accepted = ArrayList<CardIdentity>()
        val session = com.mtgscanner.scan.ScanSession(
            gate = CooldownGate(750, { now }),
            requiredMisses = 4,
            clock = { now },
            onAccepted = { accepted += it },
        )
        fun bolt() = CardIdentity(
            CatalogCard(1, "sf-bolt", "Lightning Bolt", "m14", "237", "en", "common", "nonfoil", false, false),
            Stage.SET_NUMBER, 1.0,
        )
        kotlinx.coroutines.runBlocking {
            session.submit(bolt())
            now += 400
            assertTrue(session.submit(bolt()))
            assertEquals(1, session.acceptedCount)

            // Three textless frames, one readable-but-unmatched frame, three more textless
            // frames: the gap was never four consecutive frames, so the card is still here.
            repeat(3) { session.noteMiss() }
            session.noteReadable()
            repeat(3) { session.noteMiss() }
            now += 800
            assertFalse(session.submit(bolt()))
            now += 400
            assertFalse("same held card must not count twice", session.submit(bolt()))
            assertEquals(1, session.acceptedCount)

            // Four consecutive textless frames really mean the card left.
            repeat(4) { session.noteMiss() }
            now += 800
            assertFalse(session.submit(bolt()))
            now += 400
            assertTrue("second copy after a real gap counts", session.submit(bolt()))
            assertEquals(2, session.acceptedCount)
        }
    }

    @Test
    fun `same name different printing in the same stage still confirms once`() {
        var now = 0L
        val accepted = ArrayList<CardIdentity>()
        val session = com.mtgscanner.scan.ScanSession(
            gate = CooldownGate(750, { now }),
            requiredMisses = 4,
            clock = { now },
            onAccepted = { accepted += it },
        )
        val fdc = CardIdentity(
            CatalogCard(1, "sf-bolt-fdc", "Lightning Bolt", "fdc", "163", "en", "common", "nonfoil", false, false),
            Stage.FUZZY_NAME, 0.94,
        )
        val msc = CardIdentity(
            CatalogCard(2, "sf-bolt-msc", "Lightning Bolt", "msc", "806", "en", "common", "nonfoil", false, false),
            Stage.FUZZY_NAME, 0.91,
        )
        kotlinx.coroutines.runBlocking {
            assertFalse(session.submit(fdc))
            now += 400
            assertTrue("same name, different printing must confirm the card", session.submit(msc))
            assertEquals(1, session.acceptedCount)
            assertEquals("higher-score printing wins", "fdc", accepted.single().card.setCode)

            now += 800
            assertFalse(session.submit(msc))
            now += 400
            assertFalse(session.submit(fdc))
            assertEquals("still held, still one copy", 1, session.acceptedCount)
        }
    }

    // --- Export writers: counts and finish must survive the round trip ---

    @Test
    fun `frame budget holds the brief cadence and never starves`() {
        var now = 1000L
        val budget = com.mtgscanner.scan.FrameBudget(400, { now })
        assertTrue("first frame after boot runs", budget.due())
        now += 200
        assertFalse("frame inside 300-500ms budget is skipped", budget.due())
        now += 200
        assertTrue("frame at the 400ms boundary runs", budget.due())
        // 60 frames over 10 seconds at 160ms apart: about the interval, never more than
        // ceil(10000/400)+1 = 26 OCR jobs; the camera does not stall the UI with more.
        var jobs = 0
        repeat(60) { jobs += if (budget.due()) 1 else 0; now += 160 }
        assertTrue("OCR jobs bounded to the budget ($jobs)", jobs <= 26)
    }

    @Test
    fun `manabox export keeps quantity set number and foil`() {
        val items = listOf(
            item(1, "Lightning Bolt", "m14", "237", 4),
            item(2, "Counterspell", "dmr", "45", 2, finish = "foil"),
            item(3, "Gisa, Glorious Resurrector", "etr", "195", 1),
        )
        val csv = ExportWriters.toManaBox(items).content
        val expected = "Name,Quantity,Set code,Collector number,Foil,Language\n" +
            "Lightning Bolt,4,M14,237,normal,en\n" +
            "Counterspell,2,DMR,45,foil,en\n" +
            "\"Gisa, Glorious Resurrector\",1,ETR,195,normal,en\n"
        assertEquals(expected, csv)
    }

    @Test
    fun `moxfield export is the documented 7 column collection csv`() {
        val items = listOf(
            item(1, "Tarmogoyf", "mm2", "147", 3),
            item(2, "Tarmogoyf", "me4", "154", 1, finish = "etched"),
        )
        val text = ExportWriters.toMoxfield(items).content
        val expected = "\"Count\",\"Name\",\"Edition\",\"Condition\",\"Language\",\"Foil\",\"Collector Number\"\n" +
            "\"3\",\"Tarmogoyf\",\"MM2\",\"\",\"en\",\"FALSE\",\"147\"\n" +
            "\"1\",\"Tarmogoyf\",\"ME4\",\"\",\"en\",\"TRUE\",\"154\"\n"
        assertEquals(expected, text)
    }

    @Test
    fun `empty collection exports nothing but the header`() {
        val manabox = ExportWriters.toManaBox(emptyList()).content
        assertEquals(
            "only header line",
            "Name,Quantity,Set code,Collector number,Foil,Language\n",
            manabox,
        )
        assertEquals(
            "\"Count\",\"Name\",\"Edition\",\"Condition\",\"Language\",\"Foil\",\"Collector Number\"\n",
            ExportWriters.toMoxfield(emptyList()).content,
        )
    }
}
