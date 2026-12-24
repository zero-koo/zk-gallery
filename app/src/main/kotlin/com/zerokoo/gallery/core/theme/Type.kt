package com.zerokoo.gallery.core.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

private val Material = Typography()

/** Material 의 글자 사이는 로마자에 맞춘 값이라 한글이 벌어져 보인다. */
private fun TextStyle.untracked(
    weight: FontWeight? = fontWeight,
    size: TextUnit = fontSize,
) = copy(letterSpacing = 0.sp, fontWeight = weight, fontSize = size)

internal val GalleryTypography = Typography(
    displayLarge = Material.displayLarge.untracked(),
    displayMedium = Material.displayMedium.untracked(),
    displaySmall = Material.displaySmall.untracked(),
    headlineLarge = Material.headlineLarge.untracked(),
    headlineMedium = Material.headlineMedium.untracked(),
    headlineSmall = Material.headlineSmall.untracked(),
    titleLarge = Material.titleLarge.untracked(FontWeight.SemiBold, size = 20.sp),
    titleMedium = Material.titleMedium.untracked(FontWeight.SemiBold),
    titleSmall = Material.titleSmall.untracked(FontWeight.SemiBold),
    bodyLarge = Material.bodyLarge.untracked(),
    bodyMedium = Material.bodyMedium.untracked(),
    bodySmall = Material.bodySmall.untracked(),
    labelLarge = Material.labelLarge.untracked(),
    labelMedium = Material.labelMedium.untracked(),
    labelSmall = Material.labelSmall.untracked(),
)
