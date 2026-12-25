package com.zerokoo.gallery.core.ui.glass

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w320dp-h360dp-420dpi")
class GlassScreenshotTest {
    @get:Rule
    val compose = screenRule()

    @Test fun light() = capture("light", dark = false)

    @Test fun dark() = capture("dark", dark = true)

    /** 위에서부터 불투명한 판, 진한 판, 흐린 유리, 휘는 유리. */
    private fun capture(
        name: String,
        dark: Boolean,
    ) {
        compose.setContent {
            GalleryTheme(darkTheme = dark) {
                Column {
                    GlassTier.entries.forEach { tier ->
                        CompositionLocalProvider(LocalGlassTier provides tier) {
                            val backdrop = rememberBackdrop()
                            Box(Modifier.size(320.dp, 90.dp)) {
                                Canvas(Modifier.fillMaxSize().backdropSource(backdrop)) {
                                    val side = 20.dp.toPx()
                                    for (row in 0..4) {
                                        for (column in 0..15) {
                                            drawRect(
                                                color = if ((row + column) % 2 == 0) Color.hsv(column * 22f, 0.8f, 0.9f) else Color.Black,
                                                topLeft = Offset(column * side, row * side),
                                                size = Size(side, side),
                                            )
                                        }
                                    }
                                }
                                Glass(backdrop, 32.dp, Modifier.padding(start = 20.dp, top = 12.dp).size(280.dp, 64.dp)) {
                                    Text("사진 달력 앨범", color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                }
            }
        }
        compose.onRoot().captureRoboImage("src/test/snapshots/glass-$name.png")
    }
}
