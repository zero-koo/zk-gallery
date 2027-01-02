package com.zerokoo.gallery.core.ads

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.zerokoo.gallery.BuildConfig
import com.zerokoo.gallery.core.ui.LocalIsCovered
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

/** 광고를 받지 못하면 이만큼 뒤에 다시 부른다. */
private const val RETRY_MILLIS = 60_000L

/** 광고를 그리는 부품. 보이지 않는 동안에는 [shown] 이 거짓이다. 시험에서는 구글의 광고 대신 가짜를 둔다. */
typealias AdCanvas = @Composable (slot: AdSlot, shown: Boolean, Modifier) -> Unit

/** [BelowAd] 가 비운 자리에 놓는 광고. 화면을 옮겨 다녀도 하나를 이어 쓴다. */
@Composable
fun AdBanner(
    slot: AdSlot,
    shown: Boolean,
    canvas: AdCanvas,
    modifier: Modifier = Modifier,
) = key(slot) {
    Box(modifier.adPlace(slot).testTag("ad")) { canvas(slot, shown && !LocalIsCovered.current, Modifier.matchParentSize()) }
}

/** 구글의 광고. 이 부품을 두는 순간부터 광고 SDK 가 돌고 구글과 연결된다. See docs/adr/0034. */
@Composable
fun GoogleAdCanvas(
    slot: AdSlot,
    shown: Boolean,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    // 화면 맨 위라서 키보드의 초점이 광고부터 간다. 엔터로 잘못 누르지 않게 초점을 받지 않는다.
    val view = remember(context) { AdView(context).apply { descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS } }
    val nowShown by rememberUpdatedState(shown)
    // 그리지 않기만 하면 SDK 는 보인 것으로 센다. 뷰를 숨겨야 새 광고도 부르지 않는다.
    AndroidView({ view }, modifier) { it.visibility = if (shown) View.VISIBLE else View.INVISIBLE }
    DisposableEffect(view) { onDispose { view.destroy() } }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(view, lifecycle) {
        // 전체 화면을 여닫을 때마다 아래가 다시 시작한다. 부른 것과 기다릴 때를 밖에 두어야 그때마다 또 부르지 않는다.
        var asked: Deferred<Boolean>? = null
        var nextAsk = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            GoogleAds.start(context)
            while (true) {
                delay(nextAsk - SystemClock.elapsedRealtime())
                snapshotFlow { nowShown }.first { it }
                val loading = asked ?: view.load(slot).also { asked = it }
                if (loading.await()) break
                asked = null
                nextAsk = SystemClock.elapsedRealtime() + RETRY_MILLIS
            }
        }
    }
}

/** 요청에는 광고의 자리와 크기만 담는다. 화면이나 사진에 대한 것은 넣지 않는다. */
private fun AdView.load(slot: AdSlot): Deferred<Boolean> {
    val loaded = CompletableDeferred<Boolean>()
    val size = AdSize(slot.width.value.toInt(), slot.height.value.toInt())
    loadAd(
        BannerAdRequest.Builder(BuildConfig.ADS_BANNER_ID, size).build(),
        object : AdLoadCallback<BannerAd> {
            override fun onAdLoaded(ad: BannerAd) {
                loaded.complete(true)
            }

            override fun onAdFailedToLoad(adError: LoadAdError) {
                loaded.complete(false)
            }
        },
    )
    return loaded
}
