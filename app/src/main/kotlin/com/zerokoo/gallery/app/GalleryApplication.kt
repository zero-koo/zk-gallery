package com.zerokoo.gallery.app

import android.app.Application
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GalleryApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var crashHandler: CrashHandler
    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver
    @Inject lateinit var imageLoader: Lazy<ImageLoader>

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()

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
