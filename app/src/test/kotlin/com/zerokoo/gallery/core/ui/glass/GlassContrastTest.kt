package com.zerokoo.gallery.core.ui.glass

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import com.zerokoo.gallery.core.theme.DarkColors
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.theme.LightColors
import com.zerokoo.gallery.support.contrastWith
import com.zerokoo.gallery.support.photoColors
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 그린 유리의 점을 읽어, 사진이 어떤 색이어도 위의 글이 읽히는지 본다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w1728dp-h360dp-160dpi")
class GlassContrastTest {
    @get:Rule
    val compose = screenRule()

    @Test fun `text is readable on light glass over any photo`() = check(dark = false, text = LightColors.onSurface)

    @Test fun `text is readable on dark glass over any photo`() = check(dark = true, text = DarkColors.onSurface)

    private fun check(
        dark: Boolean,
        text: Color,
    ) {
        compose.setContent {
            GalleryTheme(darkTheme = dark) {
                Column {
                    GlassTier.entries.forEach { tier ->
                        CompositionLocalProvider(LocalGlassTier provides tier) {
                            Row { photoColors.forEach { GlassOver(it) } }
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
        val screen = compose.activity.window.pixels()
        assertSoftly {
            GlassTier.entries.forEachIndexed { row, tier ->
                photoColors.forEachIndexed { column, photo ->
                    val glass = Bitmap.createBitmap(screen, column * SIDE, row * SIDE, SIDE, SIDE)
                    withClue("$tier over $photo") { glass.worstContrast(text) shouldBeGreaterThanOrEqual 4.5 }
                }
            }
        }
    }

    @Composable
    private fun GlassOver(photo: Color) {
        val backdrop = rememberBackdrop()
        Box(Modifier.size(SIDE.dp)) {
            Box(Modifier.fillMaxSize().backdropSource(backdrop).background(photo))
            Glass(backdrop, 32.dp, Modifier.fillMaxSize()) {}
        }
    }

    /** 글이 놓이는 곳만 본다. 테두리의 빛에는 글이 닿지 않는다. */
    private fun Bitmap.worstContrast(text: Color): Double {
        var worst = Double.MAX_VALUE
        for (y in INSET until height - INSET) {
            for (x in INSET until width - INSET) {
                worst = minOf(worst, Color(get(x, y)).contrastWith(text))
            }
        }
        return worst
    }

    private companion object {
        /** 160dpi 라서 1dp 가 한 점이다. */
        const val SIDE = 64
        const val INSET = 14
    }
}
