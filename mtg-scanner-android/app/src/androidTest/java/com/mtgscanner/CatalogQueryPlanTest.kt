package com.mtgscanner

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.mtgscanner.catalog.CatalogBootstrap
import com.mtgscanner.catalog.CatalogStore
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the shipped catalog (installed from the APK asset, not a hand-built fixture)
 * answers every fuzzy hot-path query through an index. A full scan of 156k rows per frame
 * is the failure this guards against.
 */
@RunWith(AndroidJUnit4::class)
class CatalogQueryPlanTest {

    private lateinit var db: SQLiteDatabase
    private lateinit var store: CatalogStore

    @Before
    fun setUp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val file = CatalogBootstrap.installIfNeeded(context)
        db = CatalogBootstrap.openReadonly(file)
        store = CatalogStore(db)
    }

    @After
    fun tearDown() {
        store.close()
    }

    @Test
    fun shippedCatalogHasAliasJoinIndexAndPrefixQueriesStayIndexed() {
        assertTrue("catalog did not install", store.count() > 150_000)
        assertTrue("idx_alias_card missing from shipped catalog", hasIndex("idx_alias_card"))

        assertTrue(
            "prefix range lost the Lightning Bolt row",
            store.namePrefixCandidates("lightning b").any {
                it.setCode == "2x2" && it.collectorNumber == "117"
            },
        )
        assertTrue("alias lookup broken", store.byExactNormalizedName("anel solar").isNotEmpty())
        assertTrue("set alias join broken", store.setAliasPairs("dmr").isNotEmpty())

        val prefixPlan = plan(
            "SELECT * FROM cards WHERE name_norm >= 'lightning b' " +
                "AND name_norm < 'lightning b' || char(0xFFFF) " +
                "ORDER BY is_variant, is_promo, id LIMIT 200",
        )
        assertFalse("name prefix query full-scans cards: $prefixPlan", prefixPlan.contains("SCAN cards"))

        val aliasPlan = plan(
            "SELECT a.alias_norm, c.id FROM cards c JOIN card_aliases a ON a.card_id = c.id " +
                "WHERE c.set_code = 'dmr' ORDER BY c.is_variant, c.is_promo, c.id LIMIT 3000",
        )
        assertFalse("alias join scans the 45k alias table: $aliasPlan", aliasPlan.contains("SCAN a"))
        assertTrue("alias join does not use idx_alias_card: $aliasPlan", aliasPlan.contains("idx_alias_card"))
    }

    private fun hasIndex(name: String): Boolean =
        db.rawQuery(
            "SELECT 1 FROM sqlite_master WHERE type='index' AND name=? LIMIT 1",
            arrayOf(name),
        ).use { it.moveToFirst() }

    private fun plan(sql: String): String =
        db.rawQuery("EXPLAIN QUERY PLAN $sql", null).use { c ->
            val lines = ArrayList<String>()
            while (c.moveToNext()) lines += c.getString(c.getColumnIndexOrThrow("detail"))
            lines.joinToString(" | ")
        }
}
