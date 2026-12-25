package com.zerokoo.gallery.app

import android.app.Application
import android.os.Build
import android.os.StrictMode
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.repository.ThemeRepository
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class GalleryApplication :
    Application(),
    Configuration.Provider,
    SingletonImageLoader.Factory {
    @Inject lateinit var workerFactory: HiltWorkerFactory

    @Inject lateinit var crashHandler: CrashHandler

    @Inject lateinit var themes: ThemeRepository

    @Inject lateinit var mediaStoreObserver: MediaStoreContentObserver

    @Inject lateinit var imageLoader: Lazy<ImageLoader>

    override fun newImageLoader(context: PlatformContext): ImageLoader = imageLoader.get()

    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setWorkerFactory(workerFactory)
                .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.DEBUG else android.util.Log.WARN)
                .build()

    override fun onCreate() {
        super.onCreate()

        crashHandler.install()
        themes.applyToSystem()

        if (BuildConfig.DEBUG) {
            // Privacy guardrail: debug builds die immediately on any network attempt.
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy
                    .Builder()
                    .detectForThisVersion()
                    .penaltyDeath()
                    .build(),
            )
        }

        mediaStoreObserver.register()
    }
}

/**
 * 안드로이드 11 은 화면을 돌리거나 창을 닫을 때 시스템이 만든 SurfaceControl 을 닫지 않는다. 그 버전에서만 닫지 않은 자원을 보지 않는다.
 * detectAll 에서 하나만 뺄 수 없어 늘어놓는다. detectIncorrectContextUse 는 안드로이드 12 부터 부를 수 있어 함께 빠진다.
 */
private fun StrictMode.VmPolicy.Builder.detectForThisVersion() =
    if (Build.VERSION.SDK_INT > Build.VERSION_CODES.R) {
        detectAll()
    } else {
        detectActivityLeaks()
            .detectContentUriWithoutPermission()
            .detectCredentialProtectedWhileLocked()
            .detectFileUriExposure()
            .detectLeakedRegistrationObjects()
            .detectLeakedSqlLiteObjects()
            .detectUntaggedSockets()
    }
