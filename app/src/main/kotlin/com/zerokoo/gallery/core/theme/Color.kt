package com.zerokoo.gallery.core.theme

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// 파랑(primary)은 오늘, 고른 것, 주된 단추에만 쓴다. 나머지는 푸른 기가 도는 회색이다. 이유는 DESIGN.md 에 있다.
// 빠뜨린 역할은 Material 의 보라색으로 채워지므로 모든 역할을 적는다.

private val TertiaryFixed = Color(0xFFFFDF9E)
private val TertiaryFixedDim = Color(0xFFFFC21A)
private val OnTertiaryFixed = Color(0xFF2A1A00)
private val OnTertiaryFixedVariant = Color(0xFF5A3F00)

private val BlueFixed = Color(0xFFDCE7FF)
private val BlueFixedDim = Color(0xFFAEC9FF)
private val OnBlueFixed = Color(0xFF04163D)
private val OnBlueFixedVariant = Color(0xFF0B3FA8)

private val NeutralFixed = Color(0xFFDBE2EB)
private val NeutralFixedDim = Color(0xFFBFC8D6)
private val OnNeutralFixed = Color(0xFF0B1322)
private val OnNeutralFixedVariant = Color(0xFF3B4558)

internal val LightColors =
    lightColorScheme(
        primary = Color(0xFF0A5CFF),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFDCE7FF),
        onPrimaryContainer = Color(0xFF062A78),
        inversePrimary = Color(0xFF8FB6FF),
        secondary = Color(0xFF0B1322),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFF0B1322),
        onSecondaryContainer = Color(0xFFFFFFFF),
        tertiary = Color(0xFF8A5A00),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFFFDF9E),
        onTertiaryContainer = Color(0xFF2A1A00),
        background = Color(0xFFF2F5F9),
        onBackground = Color(0xFF0B1322),
        surface = Color(0xFFF2F5F9),
        onSurface = Color(0xFF0B1322),
        surfaceVariant = Color(0xFFDBE2EB),
        onSurfaceVariant = Color(0xFF515C70),
        surfaceTint = Color(0xFF0A5CFF),
        inverseSurface = Color(0xFF1B2433),
        inverseOnSurface = Color(0xFFF2F5F9),
        error = Color(0xFFB3261E),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFF9DEDC),
        onErrorContainer = Color(0xFF8C1D18),
        outline = Color(0xFF6E7A8F),
        outlineVariant = Color(0xFFCAD2DE),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFD5DCE6),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        surfaceContainerLow = Color(0xFFFAFBFD),
        surfaceContainer = Color(0xFFEBEFF6),
        surfaceContainerHigh = Color(0xFFEAEFF6),
        surfaceContainerHighest = Color(0xFFE9EEF5),
        primaryFixed = BlueFixed,
        primaryFixedDim = BlueFixedDim,
        onPrimaryFixed = OnBlueFixed,
        onPrimaryFixedVariant = OnBlueFixedVariant,
        secondaryFixed = NeutralFixed,
        secondaryFixedDim = NeutralFixedDim,
        onSecondaryFixed = OnNeutralFixed,
        onSecondaryFixedVariant = OnNeutralFixedVariant,
        tertiaryFixed = TertiaryFixed,
        tertiaryFixedDim = TertiaryFixedDim,
        onTertiaryFixed = OnTertiaryFixed,
        onTertiaryFixedVariant = OnTertiaryFixedVariant,
    )

internal val DarkColors =
    darkColorScheme(
        primary = Color(0xFF6FA0FF),
        onPrimary = Color(0xFF051433),
        primaryContainer = Color(0xFF143B8F),
        onPrimaryContainer = Color(0xFFDCE7FF),
        inversePrimary = Color(0xFF0A5CFF),
        secondary = Color(0xFFF3F6FB),
        onSecondary = Color(0xFF05070B),
        secondaryContainer = Color(0xFFF3F6FB),
        onSecondaryContainer = Color(0xFF05070B),
        tertiary = Color(0xFFFFC21A),
        onTertiary = Color(0xFF2A1A00),
        tertiaryContainer = Color(0xFF5A3F00),
        onTertiaryContainer = Color(0xFFFFDF9E),
        background = Color(0xFF05070B),
        onBackground = Color(0xFFF3F6FB),
        surface = Color(0xFF05070B),
        onSurface = Color(0xFFF3F6FB),
        surfaceVariant = Color(0xFF262D3A),
        onSurfaceVariant = Color(0xFFA6B0C2),
        surfaceTint = Color(0xFF6FA0FF),
        inverseSurface = Color(0xFFF3F6FB),
        inverseOnSurface = Color(0xFF1B2433),
        error = Color(0xFFF2B8B5),
        onError = Color(0xFF601410),
        errorContainer = Color(0xFF8C1D18),
        onErrorContainer = Color(0xFFF9DEDC),
        outline = Color(0xFF7C879B),
        outlineVariant = Color(0xFF363F4F),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF2F3747),
        surfaceDim = Color(0xFF05070B),
        surfaceContainerLowest = Color(0xFF020305),
        surfaceContainerLow = Color(0xFF0E121A),
        surfaceContainer = Color(0xFF141923),
        surfaceContainerHigh = Color(0xFF1C222E),
        surfaceContainerHighest = Color(0xFF262D3A),
        primaryFixed = BlueFixed,
        primaryFixedDim = BlueFixedDim,
        onPrimaryFixed = OnBlueFixed,
        onPrimaryFixedVariant = OnBlueFixedVariant,
        secondaryFixed = NeutralFixed,
        secondaryFixedDim = NeutralFixedDim,
        onSecondaryFixed = OnNeutralFixed,
        onSecondaryFixedVariant = OnNeutralFixedVariant,
        tertiaryFixed = TertiaryFixed,
        tertiaryFixedDim = TertiaryFixedDim,
        onTertiaryFixed = OnTertiaryFixed,
        onTertiaryFixedVariant = OnTertiaryFixedVariant,
    )
