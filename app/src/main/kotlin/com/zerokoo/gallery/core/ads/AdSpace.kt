package com.zerokoo.gallery.core.ads

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.LocalOnBarColor
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.heldWhileCovered

/** 이보다 낮은 창에서는 광고가 사진의 자리를 너무 많이 가져간다. 눕힌 휴대폰이 그렇다. */
private val LowestWindow = 480.dp

/** 광고와 상태 표시줄 사이. */
private val AboveAd = 4.dp

/** 광고와 제목 사이. 제목 옆의 단추를 누르다 광고를 누르지 않게 띄운다. */
private val UnderAd = 8.dp

/** 광고의 크기. SDK 에 묻지 않고도 높이를 알아야 광고가 늦게 와도 화면이 밀리지 않는다. 그래서 크기가 정해진 배너만 쓴다. */
enum class AdSlot(
    val width: Dp,
    val height: Dp,
) {
    Narrow(320.dp, 50.dp),
    Wide(468.dp, 60.dp),
}

/** 지금 창에 놓을 광고. 창이 너무 작으면 null. */
@Composable
fun currentAdSlot(): AdSlot? {
    val slot = if (currentScreenWidth() == ScreenWidth.Narrow) AdSlot.Narrow else AdSlot.Wide
    val window = LocalWindowInfo.current.containerDpSize
    return slot.takeIf { window.width >= it.width && window.height >= LowestWindow }
}

/**
 * [slot] 의 자리를 위에 비우고 [content] 를 그 아래에 놓는다. 광고는 [AdBanner] 가 이 자리 위에 겹쳐 놓는다.
 * 자리가 없어져도 [content] 는 보던 상태를 지킨다.
 */
@Composable
fun BelowAd(
    slot: AdSlot?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var barColor by remember { mutableStateOf<Color?>(null) }
    val surface = MaterialTheme.colorScheme.surface
    // 그릴 때 읽어야 제목과 같은 프레임에 바뀐다.
    Column(modifier.fillMaxSize().drawBehind { drawRect(barColor ?: surface) }) {
        if (slot != null) {
            Box(Modifier.fillMaxWidth().padding(bottom = UnderAd), contentAlignment = Alignment.TopCenter) { AdPlate(slot) }
        }
        val taken = if (slot != null) Modifier.consumeWindowInsets(adInsets()) else Modifier
        CompositionLocalProvider(LocalOnBarColor provides { barColor = it }) {
            Box(Modifier.weight(1f).then(taken), propagateMinConstraints = true) { content() }
        }
    }
}

/** 광고가 오기 전이나 오지 않을 때 보이는 판. 누를 수 없다. */
@Composable
private fun AdPlate(slot: AdSlot) =
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            Modifier
                .adPlace(slot)
                .background(MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.shapes.small)
                .testTag("ad-space"),
    ) {
        Text(
            text = stringResource(R.string.ads),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

@Composable
internal fun Modifier.adPlace(slot: AdSlot): Modifier = windowInsetsPadding(adInsets()).padding(top = AboveAd).size(slot.width, slot.height)

/** 전체 화면이 상태 표시줄을 숨겨도 뒤의 화면은 움직이지 않는다. */
@Composable
private fun adInsets() = ScaffoldDefaults.contentWindowInsets.only(WindowInsetsSides.Top).heldWhileCovered()
