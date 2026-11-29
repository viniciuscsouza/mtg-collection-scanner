package com.mtgscanner.data.collection

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [CollectionItem::class], version = 1, exportSchema = true)
abstract class CollectionDatabase : RoomDatabase() {

    abstract fun collectionDao(): CollectionDao

    companion object {
        fun build(context: Context): CollectionDatabase =
            Room.databaseBuilder(context, CollectionDatabase::class.java, "collection.db").build()
    }
}
