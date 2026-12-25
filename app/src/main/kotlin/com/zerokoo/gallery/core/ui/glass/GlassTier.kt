package com.zerokoo.gallery.core.ui.glass

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo

/** 기기가 그릴 수 있는 유리. 뒤로 갈수록 유리에 가깝다. */
enum class GlassTier {
    /** 읽기 쉽게 하는 설정을 켠 기기. 뒤가 비치지 않는다. */
    Solid,

    /** API 30. 흐리게 할 방법이 없어 진한 판만 깐다. */
    Translucent,

    /** API 31, 32. 흐리지만 휘지 않는다. */
    Blurred,

    /** API 33 부터. */
    Refracting,
}

/** 골라 둔 단계. null 이면 기기를 따른다. 기기가 그릴 수 있는 것보다 높게 골라도 거기까지만 그린다. */
val LocalGlassTier = compositionLocalOf<GlassTier?> { null }

/** 설정은 앱 밖이나 빠른 설정에서 바뀌므로 화면이 초점을 되찾을 때마다 다시 읽는다. */
@Composable
internal fun currentGlassTier(): GlassTier {
    val best = bestGlassTier(Build.VERSION.SDK_INT)
    LocalGlassTier.current?.let { return minOf(it, best) }
    val context = LocalContext.current
    return remember(context, LocalWindowInfo.current.isWindowFocused) { if (context.prefersSolid()) GlassTier.Solid else best }
}

internal fun bestGlassTier(sdk: Int): GlassTier =
    when {
        sdk >= Build.VERSION_CODES.TIRAMISU -> GlassTier.Refracting
        sdk >= Build.VERSION_CODES.S -> GlassTier.Blurred
        else -> GlassTier.Translucent
    }

/** 고대비 글자, 높인 색 대비, 삼성의 「투명도 및 흐림 효과 줄이기」, 안드로이드의 「흐림 효과 줄이기」. */
private fun Context.prefersSolid(): Boolean = hasHighContrastText() || hasRaisedContrast() || reducesTransparency()

private fun Context.hasHighContrastText(): Boolean =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.BAKLAVA) {
        getSystemService(AccessibilityManager::class.java).isHighContrastTextEnabled
    } else {
        isOn { Settings.Secure.getInt(contentResolver, "high_text_contrast_enabled", 0) }
    }

/** 안드로이드 14 의 색 대비. 처음 값은 0 이고 「보통」이 0.5, 「높음」이 1 이다. */
private fun Context.hasRaisedContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && getSystemService(UiModeManager::class.java).contrast > 0f

/** 안드로이드의 흐림은 `isCrossWindowBlurEnabled` 로도 알 수 있지만, 절전이나 느린 기기에서도 꺼져 있어 설정을 읽는다. */
private fun Context.reducesTransparency(): Boolean =
    listOf("accessibility_reduce_transparency", "disable_window_blurs").any { isOn { Settings.Global.getInt(contentResolver, it, 0) } }

/** 공개된 이름이 아니라서 읽지 못하게 막은 기기가 있을 수 있다. 그때는 꺼진 것으로 본다. */
private inline fun isOn(read: () -> Int): Boolean =
    try {
        read() == 1
    } catch (_: SecurityException) {
        false
    }
