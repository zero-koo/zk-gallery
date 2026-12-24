package com.zerokoo.gallery.core.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.R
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
        for ((theme, colors) in mapOf("light" to LightColors, "dark" to DarkColors)) with(colors) {
            val surfaces = listOf(
                surface, surfaceContainerLowest, surfaceContainerLow,
                surfaceContainer, surfaceContainerHigh, surfaceContainerHighest,
            )
            val textColors = listOf(onSurface, onSurfaceVariant, tertiary, error)
            val pairs = surfaces.flatMap { surface -> textColors.map { it to surface } } + listOf(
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
                        contrast(text, background) shouldBeGreaterThanOrEqual 4.5
                    }
                }
            }
        }
    }

    @Test
    fun `only the star and errors have a hue`() {
        listOf(LightColors, DarkColors).forEach { colors ->
            val roles = colors.roles()
            roles.size shouldBeGreaterThanOrEqual 48
            roles
                .filterKeys { !it.contains("tertiary", ignoreCase = true) && !it.contains("error", ignoreCase = true) }
                .filterValues { it.red != it.green || it.green != it.blue }
                .keys.shouldBeEmpty()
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
            .associate { it.name to Color((it.invoke(this) as Long).toULong()) }

    private fun contrast(a: Color, b: Color): Double {
        val (dark, light) = listOf(a.luminance(), b.luminance()).sorted()
        return (light + 0.05) / (dark + 0.05)
    }
}
