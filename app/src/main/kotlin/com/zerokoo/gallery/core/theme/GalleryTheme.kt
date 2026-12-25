package com.zerokoo.gallery.core.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.ui.glass.GlassStyle
import com.zerokoo.gallery.core.ui.glass.LocalGlassStyle

private val GalleryShapes =
    Shapes(
        extraSmall = RoundedCornerShape(8.dp),
        small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp),
        large = RoundedCornerShape(24.dp),
        extraLarge = RoundedCornerShape(32.dp),
    )

/** 앱의 색, 글자, 모서리. 어디에 무엇을 쓰는지는 DESIGN.md 에 있다. */
@Composable
fun GalleryTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = GalleryShapes,
        typography = GalleryTypography,
    ) {
        CompositionLocalProvider(LocalGlassStyle provides if (darkTheme) GlassStyle.Dark else GlassStyle.Light, content)
    }
}
