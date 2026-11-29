package com.mtgscanner

import android.database.sqlite.SQLiteDatabase
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.match.MatchingEngine
import com.mtgscanner.match.OcrLine
import com.mtgscanner.match.Stage
import com.mtgscanner.recognition.Recognizer
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * Core stage probe: answers the riskiest unknown of the project.
 *   Can ML Kit read the footer (set + collector number) and can the three-stage matcher
 *   resolve REAL card images against the prebuilt catalog, fast enough on this device?
 *
 * Inputs are pushed to /data/local/tmp/mtgtest/ by scripts/push-core-test-data.sh:
 *   catalog.db                      the en+pt catalog
 *   photos/SET_NUMBER.png           named "<setcode>_<collector_number>.png"
 * Results are one JSON line per photo in logcat with tag CORE, plus a summary line.
 */
@RunWith(AndroidJUnit4::class)
class CorePipelineTest {

    private lateinit var db: SQLiteDatabase
    private lateinit var store: CatalogStore
    private lateinit var engine: MatchingEngine
    private lateinit var recognizer: Recognizer

    @Before
    fun setUp() {
        val args = InstrumentationRegistry.getArguments()
        val catalogPath = args.getString("catalog") ?: "/data/local/tmp/mtgtest/catalog.db"
        val file = File(catalogPath)
        assertTrue("catalog missing at $catalogPath (run scripts/push-core-test-data.sh)", file.exists())
        db = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
        store = CatalogStore(db)
        engine = MatchingEngine(store)
        recognizer = Recognizer()
    }

    @After
    fun tearDown() {
        recognizer.close()
        db.close()
    }

    @Test
    fun recognizeAndMatchRealCardImages() = runBlocking {
        val photosDir = File(InstrumentationRegistry.getArguments().getString("photos")
            ?: "/data/local/tmp/mtgtest/photos")
        val photos = photosDir.listFiles { f -> f.extension.equals("png", true) || f.extension.equals("jpg", true) }
            ?.sortedBy { it.name }
            ?: emptyList()
        assertTrue("no test photos in ${photosDir.path}", photos.isNotEmpty())

        // manifest.json (pushed with the photos) carries the expected card name per file,
        // so the score is "which card is this" not "which exact printing".
        val expectedNameByFile = readManifest(File(photosDir, "manifest.json"))

        var recognizedName = 0
        var exactPrint = 0
        var footerStage = 0
        var total = 0
        val endToEndMillis = ArrayList<Double>()
        for (photo in photos) {
            val (setCode, number) = photo.nameWithoutNumber()
            total++
            val t0 = SystemClock.elapsedRealtimeNanos()
            val bitmap = BitmapFactory.decodeFile(photo.absolutePath)
                ?: throw IllegalStateException("cannot decode ${photo.name}")
            val full = recognizer.recognize(bitmap)
            val footerLines = full.lines.filter { it.bottom > 0.88f }
            var identity = engine.matchFooter(footerLines)
            if (identity == null) {
                val stripped = engine.numberPairsFromFooter(footerLines)
                Log.i("CORE", "footer-miss ${photo.name} pairs=$stripped lines=${footerLines.map { it.text }}")
                identity = engine.matchNameOnly(full.lines)
            }
            val ms = (SystemClock.elapsedRealtimeNanos() - t0) / 1_000_000.0
            endToEndMillis += ms

            val expName = expectedNameByFile[photo.name]
            val nameOk = identity != null && expName != null &&
                com.mtgscanner.match.TextNorm.name(identity.card.name) ==
                com.mtgscanner.match.TextNorm.name(expName)
            val printOk = identity != null &&
                identity.card.setCode == setCode &&
                com.mtgscanner.match.TextNorm.number(identity.card.collectorNumber) ==
                com.mtgscanner.match.TextNorm.number(number)
            if (nameOk) recognizedName++
            if (printOk) exactPrint++
            if (identity?.stage == Stage.SET_NUMBER) footerStage++
            Log.i(
                "CORE",
                "RESULT file=${photo.name} expected=($setCode,$number,'$expName') " +
                    "stage=${identity?.stage} score=${identity?.score} " +
                    "got=${identity?.card?.let { "(${it.setCode},${it.collectorNumber},${it.name})" }} " +
                    "nameOk=$nameOk printOk=$printOk ocrMs=${"%.1f".format(full.ocrMillis)} totalMs=${"%.1f".format(ms)}",
            )
            bitmap.recycle()
        }

        // Query latency on the hot path: 500 exact lookups against the full catalog.
        val qTimes = ArrayList<Long>(500)
        repeat(500) {
            val t = SystemClock.elapsedRealtimeNanos()
            store.exactByNumber("m14", "237")
            qTimes += (SystemClock.elapsedRealtimeNanos() - t) / 1_000_000
        }
        qTimes.sort()
        val catalogRows = store.count()

        val sorted = endToEndMillis.sorted()
        Log.i(
            "CORE",
            "SUMMARY photos=$total nameRecog=$recognizedName exactPrint=$exactPrint footerStage=$footerStage " +
                "e2e_p50=${"%.1f".format(sorted[sorted.size / 2])}ms " +
                "e2e_p95=${"%.1f".format(sorted[(sorted.size * 0.95).toInt().coerceAtMost(sorted.lastIndex)])}ms " +
                "dbRows=$catalogRows query_p50=${qTimes[250]}ms query_p95=${qTimes[474]}ms",
        )

        // The pipeline must resolve the right card for at least 60% of clean images, or the
        // whole approach is wrong and the core stage says so loudly. Exact-printing rate and
        // footer-stage rate are logged, not asserted (old-frame cards have no collector number).
        assertTrue("nameRecog $recognizedName/$total - below 60%", recognizedName * 5 >= total * 3)
    }

    private fun File.nameWithoutNumber(): Pair<String, String> {
        val parts = nameWithoutExtension.split('_', limit = 2)
        return parts[0].lowercase() to parts[1]
    }

    private fun readManifest(manifest: File): Map<String, String> {
        if (!manifest.exists()) return emptyMap()
        val text = manifest.readText()
        val out = HashMap<String, String>()
        // minimal JSON array-of-objects parse for {file, name} pairs (no external json lib in test)
        Regex("\"file\"\\s*:\\s*\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList().let { files ->
            Regex("\"name\"\\s*:\\s*\"([^\"]+)\"").findAll(text).map { it.groupValues[1] }.toList().let { names ->
                files.zip(names).forEach { (f, n) -> out[f] = n }
            }
        }
        return out
    }
}
