package com.mtgscanner

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mtgscanner.catalog.CatalogCard
import com.mtgscanner.data.collection.CollectionDatabase
import com.mtgscanner.domain.CollectionRepository
import com.mtgscanner.domain.export.ExportWriters
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.Stage
import com.mtgscanner.scan.CooldownGate
import com.mtgscanner.scan.ScanSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Asks 5 and 6 end-to-end on the real classes (gate -> ScanSession -> Room -> export),
 * with an injected clock so no test sleeps and no coordinate taps. The sequence and the
 * hand-counted expectation are both fixed in this file.
 */
@RunWith(AndroidJUnit4::class)
class ScanEndToEndTest {

    private lateinit var db: CollectionDatabase
    private lateinit var repo: CollectionRepository
    private var fakeNow = 0L

    private val bolt = CatalogCard(1, "bolt-id", "Lightning Bolt", "m14", "237", "en", "mythic", "nonfoil,foil", false, false)
    private val counterspell = CatalogCard(2, "counter-id", "Counterspell", "dmr", "45", "en", "common", "nonfoil,foil", false, false)

    @Before
    fun setUp() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        db = Room.inMemoryDatabaseBuilder(context, CollectionDatabase::class.java).build()
        repo = CollectionRepository(db.collectionDao())
        fakeNow = 0L
    }

    @After
    fun tearDown() = db.close()

    private fun newSession(onAccepted: suspend (CardIdentity) -> Unit): ScanSession {
        val gate = CooldownGate(windowMillis = 750, clock = { fakeNow })
        return ScanSession(
            gate = gate,
            requiredMisses = 4,
            onAccepted = onAccepted,
        )
    }

    private fun idOf(card: CatalogCard) = CardIdentity(card, Stage.SET_NUMBER, 1.0)

    @Test
    fun scannedSequenceProducesHandCountedCollectionAndExports() = runBlocking {
        val session = newSession { identity -> repo.addOrIncrement(identity.card, "nonfoil") }

        // One card held still: it is confirmed by a second consecutive read, and never again.
        fakeNow = 0
        session.submit(idOf(bolt))
        repeat(10) { fakeNow += 900; session.submit(idOf(bolt)) }   // still card re-read for 9s
        assertEquals("a still card is exactly one copy", 1, repo.totalCopies())

        // Remove the card (frames with no text), then present a second copy: counted after
        // its own two-frame confirmation. This is "uma unidade de cada" plus the real 2x case.
        repeat(4) { session.noteMiss() }
        session.submit(idOf(bolt))
        assertEquals("a single sighting of a new card is not yet a copy", 1, repo.totalCopies())
        session.submit(idOf(bolt))
        assertEquals("a second copy after a real gap counts", 2, repo.totalCopies())

        // A different card is never blocked by another card's presence.
        repeat(4) { session.noteMiss() }
        fakeNow += 1000
        session.submit(idOf(counterspell))
        session.submit(idOf(counterspell))
        // foil counterspell is its own row (the FOIL toggle decides finish at add time)
        repo.addOrIncrement(counterspell, "foil")

        val items = repo.observe().first()
        assertEquals("three distinct rows", 3, items.size)
        assertEquals("bolt x2", 2, items.first { it.name == "Lightning Bolt" }.quantity)
        assertEquals("nonfoil counterspell x1", 1, items.first { it.name == "Counterspell" && it.finish == "nonfoil" }.quantity)
        assertEquals("foil counterspell x1", 1, items.first { it.name == "Counterspell" && it.finish == "foil" }.quantity)
        assertEquals(2, repo.uniqueCount())
        assertEquals(4, repo.totalCopies())

        // export mirrors the collection exactly: hand-written expected files (documented schemas)
        val itemsSorted = items
        val moxfield = ExportWriters.toMoxfield(itemsSorted).content
        assertEquals(
            "\"Count\",\"Name\",\"Edition\",\"Condition\",\"Language\",\"Foil\",\"Collector Number\"\n" +
                "\"1\",\"Counterspell\",\"DMR\",\"\",\"en\",\"TRUE\",\"45\"\n" +
                "\"1\",\"Counterspell\",\"DMR\",\"\",\"en\",\"FALSE\",\"45\"\n" +
                "\"2\",\"Lightning Bolt\",\"M14\",\"\",\"en\",\"FALSE\",\"237\"\n",
            moxfield,
        )
        val manabox = ExportWriters.toManaBox(itemsSorted).content
        assertEquals(
            "Name,Quantity,Set code,Collector number,Foil,Language\n" +
                "Counterspell,1,DMR,45,foil,en\n" +
                "Counterspell,1,DMR,45,normal,en\n" +
                "Lightning Bolt,2,M14,237,normal,en\n",
            manabox,
        )

        // Depth seam: undo removes one copy, and drops the row when it hits zero.
        repo.undo(bolt, "nonfoil")   // 2 -> 1
        assertEquals("undo steps quantity back", 1, repo.observe().first().first { it.name == "Lightning Bolt" }.quantity)
        repo.undo(bolt, "nonfoil")   // 1 -> row deleted
        assertEquals("undo past zero removes the row", 0, repo.observe().first().count { it.name == "Lightning Bolt" })
        assertEquals("foil row survives", 1, repo.observe().first().first { it.name == "Counterspell" && it.finish == "foil" }.quantity)

        // clear empties both views consistently
        repo.clear()
        assertEquals(0, repo.uniqueCount())
        assertEquals(0, repo.totalCopies())
        assertEquals("Name,Quantity,Set code,Collector number,Foil,Language\n", ExportWriters.toManaBox(emptyList()).content)
    }
}
