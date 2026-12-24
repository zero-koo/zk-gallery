package com.zerokoo.gallery.core.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// 색은 별(tertiary)과 되돌릴 수 없는 일(error)에만 있다. 이유는 DESIGN.md 에 있다.
// 빠뜨린 역할은 Material 의 보라색으로 채워지므로 모든 역할을 적는다.

private val TertiaryFixed = Color(0xFFFFDF9E)
private val TertiaryFixedDim = Color(0xFFFFC94D)
private val OnTertiaryFixed = Color(0xFF2A1A00)
private val OnTertiaryFixedVariant = Color(0xFF5A3F00)

private val NeutralFixed = Color(0xFFE3E3E3)
private val NeutralFixedDim = Color(0xFFC8C8C8)
private val OnNeutralFixed = Color(0xFF1A1A1A)
private val OnNeutralFixedVariant = Color(0xFF444444)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF1A1A1A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE3E3E3),
    onPrimaryContainer = Color(0xFF1A1A1A),
    inversePrimary = Color(0xFFE8E8E8),
    secondary = Color(0xFF1A1A1A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3E3E3),
    onSecondaryContainer = Color(0xFF1A1A1A),
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDF9E),
    onTertiaryContainer = Color(0xFF2A1A00),
    background = Color(0xFFFAFAFA),
    onBackground = Color(0xFF1A1A1A),
    surface = Color(0xFFFAFAFA),
    onSurface = Color(0xFF1A1A1A),
    surfaceVariant = Color(0xFFE3E3E3),
    onSurfaceVariant = Color(0xFF5C5C5C),
    surfaceTint = Color(0xFF1A1A1A),
    inverseSurface = Color(0xFF2F2F2F),
    inverseOnSurface = Color(0xFFF2F2F2),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF8C1D18),
    outline = Color(0xFF767676),
    outlineVariant = Color(0xFFD0D0D0),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFFFAFAFA),
    surfaceDim = Color(0xFFDADADA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F4F4),
    surfaceContainer = Color(0xFFEFEFEF),
    surfaceContainerHigh = Color(0xFFE9E9E9),
    surfaceContainerHighest = Color(0xFFE3E3E3),
    primaryFixed = NeutralFixed,
    primaryFixedDim = NeutralFixedDim,
    onPrimaryFixed = OnNeutralFixed,
    onPrimaryFixedVariant = OnNeutralFixedVariant,
    secondaryFixed = NeutralFixed,
    secondaryFixedDim = NeutralFixedDim,
    onSecondaryFixed = OnNeutralFixed,
    onSecondaryFixedVariant = OnNeutralFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant,
)

internal val DarkColors = darkColorScheme(
    primary = Color(0xFFE8E8E8),
    onPrimary = Color(0xFF1A1A1A),
    primaryContainer = Color(0xFF3A3A3A),
    onPrimaryContainer = Color(0xFFE8E8E8),
    inversePrimary = Color(0xFF1A1A1A),
    secondary = Color(0xFFE8E8E8),
    onSecondary = Color(0xFF1A1A1A),
    secondaryContainer = Color(0xFF3A3A3A),
    onSecondaryContainer = Color(0xFFE8E8E8),
    tertiary = Color(0xFFFFC94D),
    onTertiary = Color(0xFF2A1A00),
    tertiaryContainer = Color(0xFF5A3F00),
    onTertiaryContainer = Color(0xFFFFDF9E),
    background = Color(0xFF101010),
    onBackground = Color(0xFFE8E8E8),
    surface = Color(0xFF101010),
    onSurface = Color(0xFFE8E8E8),
    surfaceVariant = Color(0xFF3A3A3A),
    onSurfaceVariant = Color(0xFFB4B4B4),
    surfaceTint = Color(0xFFE8E8E8),
    inverseSurface = Color(0xFFE8E8E8),
    inverseOnSurface = Color(0xFF2F2F2F),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC),
    outline = Color(0xFF8E8E8E),
    outlineVariant = Color(0xFF444444),
    scrim = Color(0xFF000000),
    surfaceBright = Color(0xFF383838),
    surfaceDim = Color(0xFF101010),
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF181818),
    surfaceContainer = Color(0xFF1D1D1D),
    surfaceContainerHigh = Color(0xFF272727),
    surfaceContainerHighest = Color(0xFF323232),
    primaryFixed = NeutralFixed,
    primaryFixedDim = NeutralFixedDim,
    onPrimaryFixed = OnNeutralFixed,
    onPrimaryFixedVariant = OnNeutralFixedVariant,
    secondaryFixed = NeutralFixed,
    secondaryFixedDim = NeutralFixedDim,
    onSecondaryFixed = OnNeutralFixed,
    onSecondaryFixedVariant = OnNeutralFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant,
)
