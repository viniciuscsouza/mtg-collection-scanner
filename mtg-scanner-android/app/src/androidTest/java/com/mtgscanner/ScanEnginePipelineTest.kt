package com.mtgscanner

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.match.CardIdentity
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.recognition.Recognizer
import com.mtgscanner.scan.CooldownGate
import com.mtgscanner.scan.ScanEngine
import com.mtgscanner.scan.ScanSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Feeds a real Scryfall card image through the production ScanEngine (OCR -> matcher ->
 * session gate -> awaited write) and proves one held card counts once, a removed/re-presented
 * card counts again, and two concurrent frames cannot double-count.
 */
@RunWith(AndroidJUnit4::class)
class ScanEnginePipelineTest {

    private lateinit var db: SQLiteDatabase
    private lateinit var store: CatalogStore
    private lateinit var recognizer: Recognizer
    private lateinit var session: ScanSession
    private lateinit var engine: ScanEngine
    private lateinit var bitmap: Bitmap
    private val accepted = ArrayList<CardIdentity>()
    private var now = 0L

    @Before
    fun setUp() {
        val catalogPath = InstrumentationRegistry.getArguments().getString("catalog")
            ?: "/data/local/tmp/mtgtest/catalog.db"
        val catalog = File(catalogPath)
        assertTrue("catalog missing at $catalogPath", catalog.exists())
        db = SQLiteDatabase.openDatabase(catalog.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        store = CatalogStore(db)
        recognizer = Recognizer()
        session = ScanSession(
            gate = CooldownGate(windowMillis = 750, clock = { now }),
            requiredMisses = 4,
            confirmWindowMillis = 2_000,
            clock = { now },
            onAccepted = { accepted += it },
        )
        engine = ScanEngine(
            recognizer = recognizer,
            engine = MatchingEngine(store),
            session = session,
            frameIntervalMillis = 0,
            clock = { now },
        )
        val photos = InstrumentationRegistry.getArguments().getString("photos")
            ?: "/data/local/tmp/mtgtest/photos"
        bitmap = BitmapFactory.decodeFile("$photos/2x2_117.png")
            ?: error("missing $photos/2x2_117.png")
    }

    @After
    fun tearDown() {
        if (::bitmap.isInitialized && !bitmap.isRecycled) bitmap.recycle()
        if (::recognizer.isInitialized) recognizer.close()
        if (::db.isInitialized) db.close()
    }

    @Test
    fun heldCardCountsOnceAndCountsAgainAfterItLeaves() = runBlocking {
        assertNull("one sighting is not a copy", engine.onFrame(bitmap))
        val first = engine.onFrame(bitmap)
        assertNotNull("second consecutive read confirms", first)
        assertEquals("2x2", first!!.card.setCode)
        assertEquals("117", first.card.collectorNumber)
        assertEquals(1, session.acceptedCount)

        repeat(4) { session.noteMiss() }
        now += 1_000
        assertNull("first sighting after the gap", engine.onFrame(bitmap))
        val second = engine.onFrame(bitmap)
        assertNotNull("second copy after a real gap counts", second)
        assertEquals(2, session.acceptedCount)
        assertEquals(2, accepted.size)
        assertTrue(accepted.all { it.card.name == "Lightning Bolt" })
    }

    @Test
    fun twoConcurrentFramesCannotDoubleCount() = runBlocking {
        val results = listOf(
            async(Dispatchers.Default) { engine.onFrame(bitmap) },
            async(Dispatchers.Default) { engine.onFrame(bitmap) },
        ).awaitAll()
        assertEquals("exactly one of the two frames may confirm", 1, results.count { it != null })
        assertEquals(1, session.acceptedCount)
        assertEquals(1, accepted.size)
    }
}
