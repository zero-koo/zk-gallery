package com.zerokoo.gallery.feature.map

import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class PlaceReasonScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val canAsk: Boolean,
    private val partialAccess: Boolean,
) {
    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        RuntimeEnvironment.setFontScale(fontScale)
                    }
                },
            ).around(compose)

    @Test
    fun screen() {
        compose.setContent { GalleryTheme { PlaceReasonScreen(canAsk, partialAccess, onAction = {}) } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/$name.png")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("place-phone-light", "$PHONE-notnight-420dpi", 1f, true, false),
                arrayOf("place-phone-dark", "$PHONE-night-420dpi", 1f, true, false),
                arrayOf("place-folded-light", "$FOLDED-notnight-420dpi", 1f, true, false),
                arrayOf("place-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, true, false),
                arrayOf("place-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, true, false),
                arrayOf("place-partial", "$PHONE-notnight-420dpi", 1f, true, true),
                arrayOf("place-settings", "$PHONE-notnight-420dpi", 1f, false, false),
                arrayOf("place-large-text", "en-w360dp-h800dp-420dpi", 2f, true, true),
            )
    }
}
