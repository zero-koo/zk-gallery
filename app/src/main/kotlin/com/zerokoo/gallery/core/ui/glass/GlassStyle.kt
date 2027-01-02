package com.zerokoo.gallery.core.ui.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.theme.DarkColors
import com.zerokoo.gallery.core.theme.LightColors

/** 유리의 세기. 앱의 모든 유리가 이 값을 쓴다. 디버그 앱의 「유리 다듬기」에서 움직여 보고 여기에 옮긴다. */
@Immutable
data class GlassStyle(
    /** 가장자리의 그림이 안쪽에서 끌려오는 거리. */
    val refraction: Dp = 30.dp,
    /** 휘는 가장자리의 너비. */
    val bezel: Dp = 18.dp,
    val blur: Dp = 8.dp,
    val saturation: Float = 1f,
    /** 유리의 바탕. 불투명도가 진하기다. */
    val tint: Color,
    /** 뒤의 그림을 이 밝기 안으로 당긴다. 어떤 사진 위에서도 글이 읽히게 하는 값이다. */
    val darkest: Float,
    val brightest: Float,
    /** 테두리에 맺히는 빛의 세기. */
    val rim: Float,
    /** 테두리 안쪽으로 번지는 빛의 세기. */
    val glow: Float = 0.32f,
    /** 고른 자리에 까는 판과 그 위의 글. 유리 위에 유리를 겹치지 않으려고 색으로만 칠한다. */
    val selectedPlate: Color,
    val onSelectedPlate: Color,
) {
    internal fun of(kind: GlassKind): GlassStyle =
        when (kind) {
            GlassKind.Pane -> {
                this
            }

            GlassKind.Sheet -> {
                copy(blur = blur * 2, tint = tint.copy(alpha = SHEET_TINT.coerceAtLeast(tint.alpha)))
            }

            GlassKind.Droplet -> {
                copy(
                    refraction = refraction * 0.58f,
                    blur = 0.dp,
                    tint = tint.copy(alpha = 0.04f),
                    darkest = 0f,
                    brightest = 1f,
                )
            }
        }

    companion object {
        val Light =
            GlassStyle(
                tint = Color.White.copy(alpha = 0.37f),
                darkest = 0.5f,
                brightest = 1f,
                rim = 1f,
                selectedPlate = Color.White.copy(alpha = 0.8f),
                onSelectedPlate = LightColors.primary,
            )
        val Dark =
            GlassStyle(
                tint = Color(0xFF121620).copy(alpha = 0.37f),
                darkest = 0f,
                brightest = 0.5f,
                rim = 0.69f,
                // 흰색이면 밝은 사진 위에서 판이 너무 밝아져 흰 글이 읽히지 않는다.
                selectedPlate = Color(0xFF8C8C8C).copy(alpha = 0.28f),
                onSelectedPlate = DarkColors.onSurface,
            )
    }
}

private const val SHEET_TINT = 0.76f

val LocalGlassStyle = staticCompositionLocalOf { GlassStyle.Light }
