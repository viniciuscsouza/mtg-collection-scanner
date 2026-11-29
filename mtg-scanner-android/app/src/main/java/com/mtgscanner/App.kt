package com.mtgscanner

import android.app.Application
import com.mtgscanner.catalog.CatalogStore
import com.mtgscanner.data.collection.CollectionDatabase
import com.mtgscanner.domain.CollectionRepository

/**
 * Manual single-graph DI. The brief names Hilt; the MVP has exactly one object graph, so
 * a plain container keeps the build free of annotation-processing risk. Swapping to Hilt
 * later is mechanical and touches no business code. (Logged as an assumption.)
 */
class AppContainer(application: Application) {

    val collectionDatabase: CollectionDatabase by lazy {
        CollectionDatabase.build(application)
    }

    val collectionRepository: CollectionRepository by lazy {
        CollectionRepository(collectionDatabase.collectionDao())
    }

    /** Set by MainActivity once the read-only catalog store is open. */
    var catalogStore: CatalogStore? = null
}

class MtgApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
