package com.zerokoo.gallery.core.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.R
import com.zerokoo.gallery.support.contrastWith
import io.kotest.assertions.assertSoftly
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.doubles.shouldBeGreaterThanOrEqual
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ColorTest {
    @Test
    fun `text is readable on every surface it is placed on`() {
        for ((theme, colors) in mapOf("light" to LightColors, "dark" to DarkColors)) {
            with(colors) {
                val surfaces =
                    listOf(
                        surface,
                        surfaceContainerLowest,
                        surfaceContainerLow,
                        surfaceContainer,
                        surfaceContainerHigh,
                        surfaceContainerHighest,
                    )
                val textColors = listOf(onSurface, onSurfaceVariant, primary, tertiary, error)
                val pairs =
                    surfaces.flatMap { surface -> textColors.map { it to surface } } +
                        listOf(
                            onPrimary to primary,
                            onPrimaryContainer to primaryContainer,
                            onSecondary to secondary,
                            onSecondaryContainer to secondaryContainer,
                            onTertiary to tertiary,
                            onTertiaryContainer to tertiaryContainer,
                            onError to error,
                            onErrorContainer to errorContainer,
                            inverseOnSurface to inverseSurface,
                        )
                assertSoftly {
                    pairs.forEach { (text, background) ->
                        withClue("$theme $text on $background") {
                            text.contrastWith(background) shouldBeGreaterThanOrEqual 4.5
                        }
                    }
                }
            }
        }
    }

    /** 빠뜨린 역할은 Material 의 보라색이 된다. 우리 색은 별과 오류 말고는 모두 파란 쪽으로만 기운다. */
    @Test
    fun `no role is left to the purple of material`() {
        listOf(LightColors, DarkColors).forEach { colors ->
            val roles = colors.roles()
            roles.size shouldBeGreaterThanOrEqual 48
            roles
                .filterKeys { !it.contains("tertiary", ignoreCase = true) && !it.contains("error", ignoreCase = true) }
                .filterValues { it.red > it.green || it.green > it.blue }
                .keys
                .shouldBeEmpty()
        }
    }

    @Test
    @Config(qualifiers = "notnight")
    fun `the window before the first frame matches the light surface`() = windowMatches(LightColors)

    @Test
    @Config(qualifiers = "night")
    fun `the window before the first frame matches the dark surface`() = windowMatches(DarkColors)

    private fun windowMatches(colors: ColorScheme) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getColor(R.color.window_background) shouldBe colors.surface.toArgb()
    }

    /** Color 는 값 클래스라서 게터가 `getPrimary-0d7_KjU` 처럼 Long 을 준다. */
    private fun ColorScheme.roles(): Map<String, Color> =
        ColorScheme::class.java.methods
            .filter { it.name.startsWith("get") && it.returnType == Long::class.java && it.parameterCount == 0 }
            .associate { it.name to Color((checkNotNull(it.invoke(this)) as Long).toULong()) }
}
