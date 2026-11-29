package com.mtgscanner.data.collection

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
abstract class CollectionDao {

    /**
     * The brief's addOrIncrement: first scan of a printing inserts qty 1, later scans add
     * one. Done as a read-then-write transaction instead of SQLite upsert so old devices
     * work too (API 28 ships SQLite 3.22, and ON CONFLICT DO UPDATE needs 3.24).
     */
    @Transaction
    open suspend fun addOrIncrement(
        cardId: Long,
        scryfallId: String,
        name: String,
        setCode: String,
        collectorNumber: String,
        lang: String,
        finish: String,
        now: Long,
    ) {
        val existing = findByPrinting(scryfallId, finish)
        if (existing == null) {
            insert(
                CollectionItem(
                    cardId = cardId,
                    scryfallId = scryfallId,
                    name = name,
                    setCode = setCode,
                    collectorNumber = collectorNumber,
                    language = lang,
                    finish = finish,
                    quantity = 1,
                    addedAt = now,
                ),
            )
        } else {
            increment(existing.id)
        }
    }

    @Insert
    abstract suspend fun insert(item: CollectionItem)

    @Update
    abstract suspend fun update(item: CollectionItem)

    @Query("UPDATE collection_items SET quantity = quantity + 1 WHERE id = :id")
    abstract suspend fun increment(id: Long)

    /** Undo: remove one copy, and drop the row if it hits zero. */
    @Transaction
    open suspend fun removeOne(scryfallId: String, finish: String) {
        val existing = findByPrinting(scryfallId, finish) ?: return
        if (existing.quantity <= 1) delete(existing.id) else decrement(existing.id)
    }

    /** Long-press edit on a collection row. */
    @Query("UPDATE collection_items SET quantity = quantity + :delta WHERE id = :id AND quantity + :delta >= 1")
    abstract suspend fun adjust(id: Long, delta: Int)

    @Query("DELETE FROM collection_items WHERE id = :id")
    abstract suspend fun delete(id: Long)

    @Query("UPDATE collection_items SET quantity = quantity - 1 WHERE id = :id AND quantity > 1")
    abstract suspend fun decrement(id: Long)

    @Query("SELECT * FROM collection_items WHERE scryfall_id = :scryfallId AND finish = :finish LIMIT 1")
    abstract suspend fun findByPrinting(scryfallId: String, finish: String): CollectionItem?

    @Query("SELECT * FROM collection_items ORDER BY name COLLATE NOCASE ASC, finish ASC")
    abstract fun getAll(): Flow<List<CollectionItem>>

    /** "Cartas únicas" = distinct cards, not rows: foil and nonfoil of one card are one name. */
    @Query("SELECT COUNT(DISTINCT scryfall_id) FROM collection_items")
    abstract suspend fun uniqueCount(): Int

    @Query("SELECT COALESCE(SUM(quantity), 0) FROM collection_items")
    abstract suspend fun totalCopies(): Int

    @Query("DELETE FROM collection_items")
    abstract suspend fun clear()
}
