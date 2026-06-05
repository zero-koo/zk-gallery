package com.zerokoo.gallery.app

import android.app.Application
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GalleryApplication : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var crashHandler: CrashHandler
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.WARN)
            .build()

    override fun onCreate() {
        super.onCreate()

        crashHandler.install()

        if (BuildConfig.DEBUG) {
            // Privacy guardrail: debug builds die immediately on any network attempt.
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectAll()
                    .penaltyDeath()
                    .build()
            )
        }

        mediaStoreObserver.register()
    }
}
