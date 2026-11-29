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
            onAccepted = { identity -> runBlocking { onAccepted(identity) } },
        )
    }

    private fun idOf(card: CatalogCard) = CardIdentity(card, Stage.SET_NUMBER, 1.0)

    @Test
    fun scannedSequenceProducesHandCountedCollectionAndExports() = runBlocking {
        val session = newSession { identity -> repo.addOrIncrement(identity.card, "nonfoil") }

        // t=0 first bolt: counted
        fakeNow = 0
        session.submit(idOf(bolt))
        // t=100 bolt again inside cooldown: ignored (same physical card still pointed)
        fakeNow = 100
        session.submit(idOf(bolt))
        // t=900 bolt again after window: counted
        fakeNow = 900
        session.submit(idOf(bolt))
        // t=950 counterspell: different card, never blocked by bolt's cooldown: counted
        fakeNow = 950
        session.submit(idOf(counterspell))
        // foil counterspell is its own row (the FOIL toggle decides finish at add time)
        fakeNow = 1200
        repo.addOrIncrement(counterspell, "foil")

        val items = repo.observe().first()
        assertEquals("three distinct rows", 3, items.size)
        assertEquals("bolt x2", 2, items.first { it.name == "Lightning Bolt" }.quantity)
        assertEquals("nonfoil counterspell x1", 1, items.first { it.name == "Counterspell" && it.finish == "nonfoil" }.quantity)
        assertEquals("foil counterspell x1", 1, items.first { it.name == "Counterspell" && it.finish == "foil" }.quantity)
        assertEquals(2, repo.uniqueCount())
        assertEquals(4, repo.totalCopies())

        // export mirrors the collection exactly: hand-written expected files
        val itemsSorted = items
        val moxfield = ExportWriters.toMoxfield(itemsSorted).content
        assertEquals(
            "1 Counterspell* (DMR) 45\n1 Counterspell (DMR) 45\n2 Lightning Bolt (M14) 237\n",
            moxfield,
        )
        val manabox = ExportWriters.toManaBox(itemsSorted).content
        assertEquals(
            "Name,Quantity,Set,Collector Number,Foil,Language\n" +
                "Counterspell,1,DMR,45,Yes,en\n" +
                "Counterspell,1,DMR,45,No,en\n" +
                "Lightning Bolt,2,M14,237,No,en\n",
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
        assertEquals("Name,Quantity,Set,Collector Number,Foil,Language\n", ExportWriters.toManaBox(emptyList()).content)
    }
}
