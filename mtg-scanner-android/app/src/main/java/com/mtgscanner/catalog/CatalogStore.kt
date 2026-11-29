package com.mtgscanner.catalog

import android.database.sqlite.SQLiteDatabase

/**
 * Read-only access to the prebuilt catalog database (SQLite schema produced by
 * tools/catalog/build_catalog.py). Every query used by the matching engine runs on an
 * indexed column: (set_code, number_norm) or name_norm. No table scan happens on a hot path.
 */
class CatalogStore(private val db: SQLiteDatabase) {

    fun exactByNumber(setCode: String, numberNorm: String): List<CatalogCard> = query(
        "SELECT id, scryfall_id, name, set_code, collector_number, lang, rarity, finishes, is_variant " +
            "FROM cards WHERE set_code = ? AND number_norm = ?",
        arrayOf(setCode.lowercase(), numberNorm.lowercase()),
    )

    fun byExactNormalizedName(nameNorm: String): List<CatalogCard> = query(
        "SELECT id, scryfall_id, name, set_code, collector_number, lang, rarity, finishes, is_variant " +
            "FROM cards WHERE name_norm = ?",
        arrayOf(nameNorm),
    )

    /** Prefix candidates for fuzzy name matching; the name_norm index makes this a range scan. */
    fun namePrefixCandidates(nameNormPrefix: String, limit: Int = 200): List<CatalogCard> = query(
        "SELECT id, scryfall_id, name, set_code, collector_number, lang, rarity, finishes, is_variant " +
            "FROM cards WHERE name_norm LIKE ? ESCAPE '\\' LIMIT ?",
        arrayOf(escapeLike(nameNormPrefix) + "%", limit.toString()),
    )

    /** First-word candidates, for the case where OCR mangles the head of the name. */
    fun firstWordCandidates(firstWord: String, limit: Int = 400): List<CatalogCard> = query(
        "SELECT id, scryfall_id, name, set_code, collector_number, lang, rarity, finishes, is_variant " +
            "FROM cards WHERE name_norm LIKE ? ESCAPE '\\' LIMIT ?",
        arrayOf(escapeLike(firstWord) + "%", limit.toString()),
    )

    fun count(): Long = db.rawQuery("SELECT COUNT(*) FROM cards", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0L
    }

    private fun query(sql: String, args: Array<String>): List<CatalogCard> =
        db.rawQuery(sql, args).use { c ->
            val out = ArrayList<CatalogCard>()
            while (c.moveToNext()) {
                out += CatalogCard(
                    id = c.getLong(0),
                    scryfallId = c.getString(1),
                    name = c.getString(2),
                    setCode = c.getString(3),
                    collectorNumber = c.getString(4),
                    lang = c.getString(5),
                    rarity = c.getString(6),
                    finishes = c.getString(7),
                    isVariant = c.getInt(8) == 1,
                )
            }
            out
        }

    private fun escapeLike(s: String): String =
        s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}
