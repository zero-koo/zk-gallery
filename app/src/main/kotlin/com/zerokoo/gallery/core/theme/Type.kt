package com.zerokoo.gallery.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.zerokoo.gallery.R

private val Material = Typography()

/** Material 의 글자 사이는 로마자에 맞춘 값이라 한글이 벌어져 보인다. */
private fun TextStyle.untracked(
    weight: FontWeight? = fontWeight,
    size: TextUnit = fontSize,
) = copy(letterSpacing = 0.sp, fontWeight = weight, fontSize = size)

/** 날짜의 숫자. 이 글꼴에는 0 부터 9 까지만 있고, 다른 글은 기기의 글꼴로 보인다. */
val DateNumber =
    TextStyle(
        fontFamily = FontFamily(Font(R.font.barlow_semi_condensed_digits, FontWeight.SemiBold)),
        fontWeight = FontWeight.SemiBold,
    )

internal val GalleryTypography =
    Typography(
        displayLarge = Material.displayLarge.untracked(),
        displayMedium = Material.displayMedium.untracked(),
        displaySmall = Material.displaySmall.untracked(),
        headlineLarge =
            Material.headlineLarge
                .copy(fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em),
        headlineMedium = Material.headlineMedium.untracked(),
        headlineSmall =
            Material.headlineSmall
                .copy(fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.03).em),
        titleLarge = Material.titleLarge.untracked(FontWeight.Bold, size = 20.sp),
        titleMedium = Material.titleMedium.untracked(FontWeight.Bold),
        titleSmall = Material.titleSmall.untracked(FontWeight.Bold),
        bodyLarge = Material.bodyLarge.untracked(),
        bodyMedium = Material.bodyMedium.untracked(),
        bodySmall = Material.bodySmall.untracked(),
        labelLarge = Material.labelLarge.untracked(FontWeight.SemiBold),
        labelMedium = Material.labelMedium.untracked(FontWeight.SemiBold),
        labelSmall = Material.labelSmall.untracked(),
    )
