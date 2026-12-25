package com.zerokoo.gallery.core.ui.glass

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect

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

/** 기기와 상관없이 정한 단계로 그린다. null 이면 기기를 따른다. */
val LocalGlassTier = compositionLocalOf<GlassTier?> { null }

/** 설정은 앱 밖에서 바뀌므로 돌아올 때마다 다시 읽는다. */
@Composable
internal fun currentGlassTier(): GlassTier {
    LocalGlassTier.current?.let { return it }
    val context = LocalContext.current
    var tier by remember(context) { mutableStateOf(context.glassTier()) }
    LifecycleResumeEffect(context) {
        tier = context.glassTier()
        onPauseOrDispose {}
    }
    return tier
}

private fun Context.glassTier(): GlassTier = when {
    prefersSolid() -> GlassTier.Solid
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> GlassTier.Refracting
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> GlassTier.Blurred
    else -> GlassTier.Translucent
}

/** 고대비 글자, 높인 색 대비, 삼성의 「투명도 및 흐림 효과 줄이기」. */
private fun Context.prefersSolid(): Boolean = hasHighContrastText() || hasRaisedContrast() || reducesTransparency()

private fun Context.hasHighContrastText(): Boolean =
    if (Build.VERSION.SDK_INT >= 36) getSystemService(AccessibilityManager::class.java).isHighContrastTextEnabled
    else isOn { Settings.Secure.getInt(contentResolver, "high_text_contrast_enabled", 0) }

/** 안드로이드 14 의 색 대비. 처음 값은 0 이고 「보통」이 0.5, 「높음」이 1 이다. */
private fun Context.hasRaisedContrast(): Boolean =
    Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && getSystemService(UiModeManager::class.java).contrast > 0f

private fun Context.reducesTransparency(): Boolean =
    isOn { Settings.Global.getInt(contentResolver, "accessibility_reduce_transparency", 0) }

/** 공개된 이름이 아니라서 읽지 못하게 막은 기기가 있을 수 있다. 그때는 꺼진 것으로 본다. */
private inline fun isOn(read: () -> Int): Boolean = try { read() == 1 } catch (_: SecurityException) { false }
