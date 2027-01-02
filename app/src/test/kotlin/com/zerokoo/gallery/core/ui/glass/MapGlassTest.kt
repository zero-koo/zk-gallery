package com.zerokoo.gallery.core.ui.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.floats.shouldBeLessThan
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 길 이름처럼 가는 검은 줄이 있는 지도 위에 유리 하나를 둔다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h300dp-160dpi")
class MapGlassTest {
    @get:Rule
    val compose = screenRule()

    private val sight = MapSight()

    @Before
    fun show() =
        compose.setContent {
            GalleryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalMapSight provides sight) {
                    val backdrop = rememberMapBackdrop()
                    Box {
                        Box(
                            Modifier.size(400.dp, 100.dp).backdropSource(backdrop).drawBehind {
                                drawRect(Color.White)
                                for (x in 0..400 step 8) drawRect(Color.Black, Offset(x.toFloat(), 0f), Size(2f, size.height))
                            },
                        )
                        Glass(backdrop, 32.dp, Modifier.offset(20.dp, 18.dp).size(200.dp, 64.dp)) {}
                    }
                }
            }
        }

    /** 유리 가운데의 가로줄에서 가장 밝은 점과 가장 어두운 점의 차이. */
    private fun unevenness(): Float {
        compose.waitForIdle()
        val screen = compose.activity.window.pixels()
        val line = (80..160).map { Color(screen[it, 50]).luminance() }
        return line.max() - line.min()
    }

    @Test
    fun `thin lines of the map melt away in the glass`() {
        unevenness() shouldBeLessThan 0.02f
    }

    @Test
    fun `a map that cannot be seen gets the nearly opaque plate`() {
        sight.isSeen = false
        unevenness() shouldBeGreaterThan 0.1f
        sight.isSeen = true
        unevenness() shouldBeLessThan 0.02f
    }
}
