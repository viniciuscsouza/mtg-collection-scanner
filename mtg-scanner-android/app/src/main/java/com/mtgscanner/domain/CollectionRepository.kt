package com.mtgscanner.domain

import com.mtgscanner.data.collection.CollectionDao
import com.mtgscanner.data.collection.CollectionItem
import com.mtgscanner.catalog.CatalogCard
import kotlinx.coroutines.flow.Flow

/**
 * The collection repository from the brief: addOrIncrement, getAll, clear, export.
 * Finish is picked at add time (the scan screen has a FOIL toggle; the OCR cannot
 * tell foil apart reliably, so the user decides, and every copy goes to the right row).
 */
class CollectionRepository(private val dao: CollectionDao) {

    fun observe(): Flow<List<CollectionItem>> = dao.getAll()

    suspend fun addOrIncrement(card: CatalogCard, finish: String) {
        dao.addOrIncrement(
            cardId = card.id,
            scryfallId = card.scryfallId,
            name = card.name,
            setCode = card.setCode,
            collectorNumber = card.collectorNumber,
            lang = card.lang,
            finish = finish,
            now = System.currentTimeMillis(),
        )
    }

    suspend fun uniqueCount(): Int = dao.uniqueCount()
    suspend fun totalCopies(): Int = dao.totalCopies()
    suspend fun clear() = dao.clear()

    suspend fun undo(card: CatalogCard, finish: String) = dao.removeOne(card.scryfallId, finish)
    suspend fun adjust(id: Long, delta: Int) = dao.adjust(id, delta)
    suspend fun removeRow(id: Long) = dao.delete(id)
}
