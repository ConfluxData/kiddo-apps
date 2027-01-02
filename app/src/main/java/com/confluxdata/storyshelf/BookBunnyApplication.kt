package com.confluxdata.storyshelf

import android.app.Application

class BookBunnyApplication : Application() {
    var catalogLoadFailed = false
        private set
    override fun onCreate() {
        super.onCreate()
        try {
            PublisherCatalog.initialize {
                try { assets.open(PublisherCatalog.ASSET) }
                catch (missing: java.io.FileNotFoundException) { if (BuildConfig.CATALOG_REQUIRED) throw missing else null }
            }
        } catch (_: Exception) { catalogLoadFailed = true }
    }
}
