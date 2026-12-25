package com.zerokoo.gallery.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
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

/** 메뉴 뒤에 어떤 색의 사진이 와도 고른 자리와 더보기의 장수가 읽히는지 본다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h600dp-160dpi")
class MenuContrastTest {
    @get:Rule
    val compose = screenRule()

    private var photo by mutableStateOf(Color.Black)

    @Test fun `light`() = check(dark = false, selected = LightColors.primary, count = LightColors.onSurfaceVariant)

    @Test fun `dark`() = check(dark = true, selected = DarkColors.onSurface, count = DarkColors.onSurfaceVariant)

    private fun check(
        dark: Boolean,
        selected: Color,
        count: Color,
    ) {
        compose.setContent {
            GalleryTheme(darkTheme = dark) { PlaceholderApp(photos = { Box(Modifier.fillMaxSize().background(photo)) }) }
        }
        assertSoftly {
            photoColors.forEach {
                photo = it
                withClue("고른 자리, $photo") {
                    behind(compose.onNode(hasText("사진") and isSelectable()), 0.12f).contrastWith(selected) shouldBeGreaterThanOrEqual 4.5
                }
            }
            compose.onNode(hasContentDescription("더보기") and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
            photoColors.forEach {
                photo = it
                withClue("더보기의 장수, $photo") {
                    behind(compose.onNode(hasText("휴지통") and hasClickAction()), 0.8f).contrastWith(count) shouldBeGreaterThanOrEqual 4.5
                }
            }
        }
    }

    /** 가운데 높이에서 왼쪽부터 [across] 만큼 간 곳의 바탕. 글과 아이콘이 없는 자리를 고른다. */
    private fun behind(
        node: SemanticsNodeInteraction,
        across: Float,
    ): Color {
        compose.waitForIdle()
        val bounds = node.fetchSemanticsNode().boundsInWindow
        val at = Offset(bounds.left + bounds.width * across, bounds.center.y)
        return Color(
            compose.activity.window
                .pixels()
                .get(at.x.toInt(), at.y.toInt()),
        )
    }
}
