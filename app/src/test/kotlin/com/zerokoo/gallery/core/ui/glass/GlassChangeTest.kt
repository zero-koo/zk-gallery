package com.zerokoo.gallery.core.ui.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 왼쪽 반은 [left], 오른쪽 반은 파란 그림 위에 유리 하나를 둔다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w400dp-h300dp-160dpi")
class GlassChangeTest {
    @get:Rule
    val compose = screenRule()

    private var left by mutableStateOf(Color.Red)
    private var x by mutableStateOf(20.dp)
    private var tier by mutableStateOf(GlassTier.Refracting)
    private var photos by mutableStateOf(listOf(0))

    @Before
    fun show() =
        compose.setContent {
            GalleryTheme(darkTheme = false) {
                CompositionLocalProvider(LocalGlassTier provides tier) {
                    val backdrop = rememberBackdrop()
                    Box {
                        photos.forEach { photo ->
                            key(photo) {
                                Row(Modifier.backdropSource(backdrop)) {
                                    Box(Modifier.size(200.dp, 100.dp).background(left))
                                    Box(Modifier.size(200.dp, 100.dp).background(Color.Blue))
                                }
                            }
                        }
                        Glass(backdrop, 32.dp, Modifier.offset(x, 18.dp).size(120.dp, 64.dp)) {}
                    }
                }
            }
        }

    /** 유리 한가운데의 색. */
    private fun seen(): Color {
        compose.waitForIdle()
        return Color(
            compose.activity.window
                .pixels()
                .get((x.value + 60).toInt(), 50),
        )
    }

    private fun Color.isReddish() = red shouldBeGreaterThan blue

    private fun Color.isBluish() = red shouldBeLessThan blue

    @Test
    fun `the glass shows what is behind it now`() {
        seen().isReddish()
        left = Color.Blue
        seen().isBluish()
    }

    @Test
    fun `glass that moves shows what is behind its new place`() {
        seen().isReddish()
        x = 260.dp
        seen().isBluish()
    }

    @Test
    fun `the glass shows the new screen after the old one fades out`() {
        seen().isReddish()
        photos = listOf(0, 1)
        seen().isReddish()
        photos = listOf(1)
        seen().isReddish()
    }

    @Test
    fun `the glass turns solid and back`() {
        tier = GlassTier.Solid
        seen() shouldBe Color.White
        tier = GlassTier.Refracting
        seen().isReddish()
    }
}
