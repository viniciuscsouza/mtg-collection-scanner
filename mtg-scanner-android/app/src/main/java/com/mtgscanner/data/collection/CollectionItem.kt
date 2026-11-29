package com.mtgscanner.data.collection

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * What the user owns, one row per (card printing, finish). Quantity is the count.
 * name/set/number are denormalized from the catalog so listing and export never join.
 */
@Entity(
    tableName = "collection_items",
    indices = [Index(value = ["scryfall_id", "finish"], unique = true)],
)
data class CollectionItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "card_id") val cardId: Long,
    @ColumnInfo(name = "scryfall_id") val scryfallId: String,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "set_code") val setCode: String,
    @ColumnInfo(name = "collector_number") val collectorNumber: String,
    @ColumnInfo(name = "lang") val language: String,
    @ColumnInfo(name = "finish") val finish: String = "nonfoil",
    @ColumnInfo(name = "quantity") val quantity: Int = 1,
    @ColumnInfo(name = "added_at") val addedAt: Long,
)
