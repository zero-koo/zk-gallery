package com.zerokoo.gallery.app

import android.app.Application
import android.os.Build
import android.os.StrictMode
import android.os.strictmode.InstanceCountViolation
import android.os.strictmode.Violation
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

    @Inject lateinit var adFreeCheck: AdFreeCheck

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
            val closedActivities = ClosedActivities(this) { error("닫힌 액티비티가 샌다: $it") }
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy
                    .Builder()
                    .detectForThisVersion()
                    .penaltyLog()
                    .penaltyListener(mainExecutor) { violation ->
                        when {
                            violation is InstanceCountViolation -> closedActivities.checkWhenSettled()
                            !violation.isFromGoogleMaps() && !violation.isFromAdsOrBilling() -> throw violation
                        }
                    }.build(),
            )
        }

        mediaStoreObserver.register()
        adFreeCheck.register()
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

/**
 * 구글 지도는 구글 플레이 서비스에서 받아 온 코드로 그리고, 그 코드가 규칙을 어긴다. 구글도 알고 있는 일이라 거기서 난 것만 넘긴다.
 * https://developers.google.com/maps/documentation/android-sdk/releases
 */
private fun Violation.isFromGoogleMaps() =
    passesThrough { frame ->
        // 받아 온 코드는 클래스의 이름이 m.ay 처럼 줄어 있어 파일의 이름으로 안다.
        "mapsdynamite" in frame.fileName.orEmpty() || frame.className.startsWith("com.google.android.gms.maps.")
    }

/**
 * 광고 SDK 와 광고만 쓰는 웹뷰는 액티비티가 아닌 앱의 컨텍스트로 창을 묻고, 결제 라이브러리는 표시하지 않은 소켓으로 자기 상태를 구글에 알린다.
 * 광고 SDK 는 Cronet 으로 연결하고, Play 서비스의 것이 없거나 낡은 기기에서는 자바로 된 것이 표시하지 않은 소켓을 연다.
 * 광고 SDK 가 Play 서비스에 잇는 일은 다른 스레드로 넘어가 광고의 프레임이 남지 않아서, 잇는 코드(gms.common)로 안다. 이 앱이 거기서 바로 부르는 것은 지도가 Play 서비스가 있는지 묻는 것뿐이다.
 * 그 코드에서 난 것만 넘긴다. See docs/adr/0034.
 */
internal fun Violation.isFromAdsOrBilling() =
    passesThrough { frame ->
        // 웹뷰의 클래스는 이름이 WV.LX 처럼 줄어 있어 파일의 이름으로 안다.
        frame.fileName.orEmpty().startsWith("chromium-") || AdsAndBilling.any(frame.className::startsWith)
    }

private fun Violation.passesThrough(isTheirs: (StackTraceElement) -> Boolean) =
    generateSequence<Throwable>(this) { it.cause }.flatMap { it.stackTrace.asSequence() }.any(isTheirs)

private val AdsAndBilling =
    listOf(
        "ads_mobile_sdk.",
        "com.google.android.libraries.ads.",
        "com.google.android.gms.common.",
        "org.chromium.net.",
        "com.google.android.datatransport.",
    )
