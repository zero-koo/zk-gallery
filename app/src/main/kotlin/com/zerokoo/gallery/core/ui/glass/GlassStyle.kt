package com.zerokoo.gallery.core.ui.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** 유리의 세기. 앱의 모든 유리가 이 값을 쓴다. 디버그 앱의 「유리 다듬기」에서 움직여 보고 여기에 옮긴다. */
@Immutable
data class GlassStyle(
    /** 가장자리의 그림이 안쪽에서 끌려오는 거리. */
    val refraction: Dp = 38.dp,
    /** 휘는 가장자리의 너비. */
    val bezel: Dp = 24.dp,
    val blur: Dp = 8.dp,
    val saturation: Float = 1.5f,
    /** 유리의 바탕. 불투명도가 진하기다. */
    val tint: Color,
    /** 뒤의 그림을 이 밝기 안으로 당긴다. 어떤 사진 위에서도 글이 읽히게 하는 값이다. */
    val darkest: Float,
    val brightest: Float,
    /** 테두리에 맺히는 빛의 세기. */
    val rim: Float,
    /** 테두리 안쪽으로 번지는 빛의 세기. */
    val glow: Float = 0.32f,
) {
    internal fun of(kind: GlassKind): GlassStyle = when (kind) {
        GlassKind.Pane -> this
        GlassKind.Droplet -> copy(refraction = refraction * 0.58f, blur = 0.dp, tint = tint.copy(alpha = 0.04f), darkest = 0f, brightest = 1f)
    }

    companion object {
        val Light = GlassStyle(tint = Color.White.copy(alpha = 0.6f), darkest = 0.3f, brightest = 1f, rim = 0.95f)
        val Dark = GlassStyle(tint = Color(0xFF121620).copy(alpha = 0.64f), darkest = 0f, brightest = 0.55f, rim = 0.55f)
    }
}

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.Light }
