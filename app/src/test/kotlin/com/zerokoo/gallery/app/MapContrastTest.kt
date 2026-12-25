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
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.graphics.get
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.theme.DarkColors
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.theme.LightColors
import com.zerokoo.gallery.support.contrastWith
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 지도의 길과 길 이름이 메뉴 뒤에 와도 메뉴의 글이 읽히는지. 지도의 스타일에 적힌 모든 색으로 본다. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h600dp-160dpi")
class MapContrastTest {
    @get:Rule
    val compose = screenRule()

    private var behind by mutableStateOf(Color.Black)

    @Test fun light() = check(dark = false, style = R.raw.map_light, text = LightColors.onSurface, selected = LightColors.primary)

    @Test fun dark() = check(dark = true, style = R.raw.map_dark, text = DarkColors.onSurface, selected = DarkColors.onSurface)

    private fun check(
        dark: Boolean,
        style: Int,
        text: Color,
        selected: Color,
    ) {
        val json =
            compose.activity.resources
                .openRawResource(style)
                .bufferedReader()
                .readText()
        val colors =
            Regex("#([0-9a-fA-F]{6})")
                .findAll(json)
                .map { Color(0xFF000000 or it.groupValues[1].toLong(radix = 16)) }
                .toSet()
        colors.shouldNotBeEmpty()
        compose.setContent {
            GalleryTheme(darkTheme = dark) { PlaceholderApp(map = { Box(Modifier.fillMaxSize().background(behind)) }) }
        }
        compose.onNode(hasText("지도") and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        assertSoftly {
            colors.forEach { color ->
                behind = color
                withClue("다른 자리, $color") { plateOf("달력").contrastWith(text) shouldBeGreaterThanOrEqual 4.5 }
                withClue("고른 자리, $color") { plateOf("지도").contrastWith(selected) shouldBeGreaterThanOrEqual 4.5 }
            }
        }
    }

    /** 글과 아이콘이 없는 왼쪽의 바탕. */
    private fun plateOf(tab: String): Color {
        compose.waitForIdle()
        val bounds = compose.onNode(hasText(tab) and isSelectable()).fetchSemanticsNode().boundsInWindow
        val at = Offset(bounds.left + bounds.width * 0.2f, bounds.center.y)
        return Color(compose.activity.window.pixels()[at.x.toInt(), at.y.toInt()])
    }
}
