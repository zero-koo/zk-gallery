package com.zerokoo.gallery.core.ui

import android.graphics.Color
import android.view.View
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.graphics.get
import androidx.core.net.toUri
import androidx.core.view.drawToBitmap
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class CoveredScreenTest {
    private val compose = screenRule()
    private val broken = mutableSetOf(1L)

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(DrawnPhotos(broken, plain = Color.RED)).around(compose)

    private var isCovered by mutableStateOf(false)

    private fun show(content: @Composable () -> Unit) =
        compose.setContent { CompositionLocalProvider(LocalIsCovered provides isCovered, content) }

    private fun cover(covered: Boolean) {
        isCovered = covered
        compose.waitForIdle()
    }

    @Test
    fun `the covered screen keeps its insets until it is seen again`() {
        var bar by mutableIntStateOf(60)
        val bars =
            object : WindowInsets {
                override fun getLeft(
                    density: Density,
                    layoutDirection: LayoutDirection,
                ) = 0

                override fun getTop(density: Density) = bar

                override fun getRight(
                    density: Density,
                    layoutDirection: LayoutDirection,
                ) = 0

                override fun getBottom(density: Density) = 0
            }
        val seen = mutableListOf<Int>()
        show {
            val top = bars.heldWhileCovered().getTop(LocalDensity.current)
            SideEffect { seen += top }
        }
        cover(true)
        seen.clear()
        bar = 0
        compose.waitForIdle()
        seen shouldBe emptyList()

        cover(false)
        seen.last() shouldBe 0
    }

    @Test
    fun `a broken thumbnail is read again after the screen was covered`() {
        show { ThumbnailImage(Thumbnail("content://media/1".toUri(), 1L, ThumbnailSize.entries.first()), Modifier.size(40.dp)) }
        compose.waitForIdle()
        corner() shouldNotBe Color.RED

        broken.clear()
        cover(true)
        cover(false)
        corner() shouldBe Color.RED
    }

    private fun corner() =
        compose.runOnIdle {
            compose.activity
                .findViewById<View>(android.R.id.content)
                .drawToBitmap()[2, 2]
        }
}
