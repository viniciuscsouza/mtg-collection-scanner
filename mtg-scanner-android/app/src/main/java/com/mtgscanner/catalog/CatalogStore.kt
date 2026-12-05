package com.mtgscanner.catalog

import android.database.sqlite.SQLiteDatabase

/**
 * Read-only access to the prebuilt catalog database (SQLite schema produced by
 * tools/catalog/build_catalog.py). Every query used by the matching engine runs on an
 * indexed column: (set_code, number_norm), number_norm, name_norm, or alias_norm.
 * No full-table scan happens on a hot path.
 */
class CatalogStore(private val db: SQLiteDatabase) {

    private val cardCols =
        "id, scryfall_id, name, set_code, collector_number, lang, rarity, finishes, is_variant, is_promo"
    private val aliasedCardCols =
        "c.id, c.scryfall_id, c.name, c.set_code, c.collector_number, c.lang, c.rarity, c.finishes, c.is_variant, c.is_promo"

    private val hasAliases: Boolean = db.rawQuery(
        "SELECT 1 FROM sqlite_master WHERE type='table' AND name='card_aliases' LIMIT 1",
        null,
    ).use { it.moveToFirst() }

    fun exactByNumber(setCode: String, numberNorm: String): List<CatalogCard> = query(
        "SELECT $cardCols FROM cards WHERE set_code = ? AND number_norm = ? " +
            "ORDER BY is_variant ASC, is_promo ASC, id ASC",
        arrayOf(setCode.lowercase(), numberNorm.lowercase()),
    )

    /** All non-List printings with a given normalized collector number (indexed on number_norm). */
    fun byCollectorNumber(numberNorm: String, limit: Int = 600): List<CatalogCard> = query(
        "SELECT $cardCols FROM cards WHERE number_norm = ? AND set_code != 'plst' " +
            "ORDER BY is_variant ASC, is_promo ASC, id ASC LIMIT ?",
        arrayOf(numberNorm.lowercase(), limit.toString()),
    )

    fun byExactNormalizedName(nameNorm: String): List<CatalogCard> {
        val primary = query(
            "SELECT $cardCols FROM cards WHERE name_norm = ? ORDER BY is_variant ASC, is_promo ASC, id ASC",
            arrayOf(nameNorm),
        )
        if (!hasAliases) return primary
        val aliased = query(
            "SELECT $aliasedCardCols FROM card_aliases a JOIN cards c ON c.id = a.card_id " +
                "WHERE a.alias_norm = ? ORDER BY c.is_variant ASC, c.is_promo ASC, c.id ASC",
            arrayOf(nameNorm),
        )
        return mergeUnique(primary, aliased)
    }

    /** Direct lookup when both card name (or alias) and collector number are known. */
    fun byNameAndNumber(nameNorm: String, numberNorm: String): List<CatalogCard> {
        val num = numberNorm.lowercase()
        val primary = query(
            "SELECT $cardCols FROM cards WHERE name_norm = ? AND number_norm = ? AND set_code != 'plst' " +
                "ORDER BY is_variant ASC, is_promo ASC, id ASC",
            arrayOf(nameNorm, num),
        )
        if (!hasAliases) return primary
        val aliased = query(
            "SELECT $aliasedCardCols FROM card_aliases a JOIN cards c ON c.id = a.card_id " +
                "WHERE a.alias_norm = ? AND c.number_norm = ? AND c.set_code != 'plst' " +
                "ORDER BY c.is_variant ASC, c.is_promo ASC, c.id ASC",
            arrayOf(nameNorm, num),
        )
        return mergeUnique(primary, aliased)
    }

    /** Prefix candidates for fuzzy name matching via an indexed range scan on name_norm. */
    fun namePrefixCandidates(nameNormPrefix: String, limit: Int = 200): List<CatalogCard> {
        val (lower, upper) = prefixRange(nameNormPrefix)
        val primary = query(
            "SELECT $cardCols FROM cards WHERE name_norm >= ? AND name_norm < ? " +
                "ORDER BY is_variant ASC, is_promo ASC, id ASC LIMIT ?",
            arrayOf(lower, upper, limit.toString()),
        )
        if (!hasAliases) return primary
        val aliased = query(
            "SELECT $aliasedCardCols FROM card_aliases a JOIN cards c ON c.id = a.card_id " +
                "WHERE a.alias_norm >= ? AND a.alias_norm < ? " +
                "ORDER BY c.is_variant ASC, c.is_promo ASC, c.id ASC LIMIT ?",
            arrayOf(lower, upper, limit.toString()),
        )
        return mergeUnique(primary, aliased)
    }

    /**
     * Distinct-name candidates sharing a prefix/first word, avoiding alphabetical truncation
     * caused by cards with hundreds of reprints (e.g. "the ...", "goblin ...").
     */
    fun firstWordCandidates(firstWord: String, limit: Int = 400): List<CatalogCard> {
        val (lower, upper) = prefixRange(firstWord)
        val primary = query(
            "SELECT $cardCols FROM cards WHERE id IN (" +
                "SELECT MIN(id) FROM cards WHERE name_norm >= ? AND name_norm < ? " +
                "GROUP BY name_norm LIMIT ?" +
                ") ORDER BY is_variant ASC, is_promo ASC, id ASC",
            arrayOf(lower, upper, limit.toString()),
        )
        if (!hasAliases) return primary
        val aliased = query(
            "SELECT $aliasedCardCols FROM card_aliases a JOIN cards c ON c.id = a.card_id " +
                "WHERE a.alias_norm >= ? AND a.alias_norm < ? GROUP BY a.alias_norm " +
                "ORDER BY c.is_variant ASC, c.is_promo ASC, c.id ASC LIMIT ?",
            arrayOf(lower, upper, limit.toString()),
        )
        return mergeUnique(primary, aliased)
    }

    /** All printings of a set (small: 100-400 rows) for set-scoped name comparison. */
    fun setRows(setCode: String, limit: Int = 2000): List<CatalogCard> = query(
        "SELECT $cardCols FROM cards WHERE set_code = ? " +
            "ORDER BY is_variant ASC, is_promo ASC, id ASC LIMIT ?",
        arrayOf(setCode.lowercase(), limit.toString()),
    )

    /**
     * Distinct alias names belonging to cards of a specific set (for PT / DFC set-scoped
     * matches). idx_alias_card(card_id) keeps the join off the 45k-row alias scan.
     */
    fun setAliasPairs(setCode: String, limit: Int = 3000): List<Pair<String, CatalogCard>> {
        if (!hasAliases) return emptyList()
        return db.rawQuery(
            "SELECT a.alias_norm, $aliasedCardCols FROM cards c JOIN card_aliases a ON a.card_id = c.id " +
                "WHERE c.set_code = ? ORDER BY c.is_variant ASC, c.is_promo ASC, c.id ASC LIMIT ?",
            arrayOf(setCode.lowercase(), limit.toString()),
        ).use { c ->
            val out = ArrayList<Pair<String, CatalogCard>>()
            while (c.moveToNext()) {
                val aliasNorm = c.getString(0)
                val card = CatalogCard(
                    id = c.getLong(1),
                    scryfallId = c.getString(2),
                    name = c.getString(3),
                    setCode = c.getString(4),
                    collectorNumber = c.getString(5),
                    lang = c.getString(6),
                    rarity = c.getString(7),
                    finishes = c.getString(8),
                    isVariant = c.getInt(9) == 1,
                    isPromo = c.getInt(10) == 1,
                )
                out += aliasNorm to card
            }
            out
        }
    }

    /** True if the catalog knows this set code at all (kills false set tokens cheaply). */
    fun setExists(setCode: String): Boolean = db.rawQuery(
        "SELECT 1 FROM cards WHERE set_code = ? LIMIT 1",
        arrayOf(setCode.lowercase()),
    ).use { it.moveToFirst() }

    fun count(): Long = db.rawQuery("SELECT COUNT(*) FROM cards", null).use {
        if (it.moveToFirst()) it.getLong(0) else 0L
    }

    /** Release the read-only handle (boot failure/retry, instrumentation teardown). */
    fun close() = db.close()

    private fun mergeUnique(a: List<CatalogCard>, b: List<CatalogCard>): List<CatalogCard> {
        if (b.isEmpty()) return a
        if (a.isEmpty()) return b
        val seen = HashSet<Long>(a.size + b.size)
        val out = ArrayList<CatalogCard>(a.size + b.size)
        for (item in a) if (seen.add(item.id)) out += item
        for (item in b) if (seen.add(item.id)) out += item
        return out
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
                    isPromo = c.getInt(9) == 1,
                )
            }
            out
        }

    /**
     * Half-open range that covers every string starting with [prefix] under SQLite's BINARY
     * collation. Using >= / < keeps the query on idx_name / idx_alias_norm; LIKE '%...' would
     * force a full scan of all 156k rows.
     */
    private fun prefixRange(prefix: String): Pair<String, String> =
        prefix to prefix + "\uFFFF"
}
