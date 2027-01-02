package com.zerokoo.gallery.core.ads

import android.content.Context
import androidx.core.content.edit
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration.MaxAdContentRating
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration.PublisherPrivacyPersonalizationState
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.core.image.readApart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** 광고 SDK. 이 앱을 쓴 것에 맞춘 광고를 고르지 않고, SDK 가 모으는 것을 줄일 수 있는 만큼 줄인다. See docs/adr/0034. */
internal object GoogleAds {
    private val starting = Mutex()

    /** 앱을 켠 뒤 처음 부를 때만 켠다. 켜는 일은 도중에 멈출 수 없어, 닫힌 액티비티를 붙잡지 않게 부른 쪽과 떨어져서 한다. */
    suspend fun start(context: Context) {
        val app = context.applicationContext
        readApart(Dispatchers.IO, letGo = {}) {
            starting.withLock {
                if (MobileAds.isInitialized) return@withLock
                // SDK 가 광고를 부를 때 기본 설정 파일에서 읽는다. 1 이면 개인 정보를 다른 회사와 나누는 광고를 막는다.
                app.getSharedPreferences("${app.packageName}_preferences", Context.MODE_PRIVATE).edit(commit = true) {
                    putInt("gad_rdp", 1)
                }
                val requests =
                    RequestConfiguration
                        .Builder()
                        .setPublisherPrivacyPersonalizationState(PublisherPrivacyPersonalizationState.DISABLED)
                        .setMaxAdContentRating(MaxAdContentRating.MAX_AD_CONTENT_RATING_G)
                        .setCoarseLocationCollectionEnabled(false)
                        .build()
                MobileAds.initialize(
                    app,
                    InitializationConfig
                        .Builder(BuildConfig.ADS_APP_ID)
                        .setRequestConfiguration(requests)
                        .disableSdkCrashReporting()
                        .disableMediationAdapterInitialization()
                        .build(),
                )
                MobileAds.putPublisherFirstPartyIdEnabled(false)
            }
        }
    }
}
