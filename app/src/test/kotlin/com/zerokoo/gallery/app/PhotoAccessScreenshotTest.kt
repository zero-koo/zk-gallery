package com.zerokoo.gallery.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.feature.grid.GridContent
import com.zerokoo.gallery.feature.permission.PermissionScreen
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
class PhotoAccessScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val screen: Screen,
) {
    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(object : ExternalResource() {
            override fun before() {
                RuntimeEnvironment.setQualifiers(qualifiers)
                RuntimeEnvironment.setFontScale(fontScale)
            }
        })
        .around(compose)

    @Test
    fun screen() {
        compose.setContent { GalleryTheme { screen.content() } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/$name.png")
    }

    enum class Screen(val content: @Composable () -> Unit) {
        Ask({ PermissionScreen(canAsk = true, onAllow = {}, onOpenSettings = {}) }),
        Settings({ PermissionScreen(canAsk = false, onAllow = {}, onOpenSettings = {}) }),
        Picked({ GridContent(pickedCount = 12, onPickPhotos = {}) }),
        NonePicked({ GridContent(pickedCount = 0, onPickPhotos = {}) }),
    }

    companion object {
        private const val PHONE = "ko-rKR-w411dp-h914dp"
        private const val UNFOLDED = "ko-rKR-w880dp-h960dp"

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = buildList {
            listOf("permission" to Screen.Ask, "picked" to Screen.Picked).forEach { (name, screen) ->
                add(arrayOf("$name-phone-light", "$PHONE-notnight-420dpi", 1f, screen))
                add(arrayOf("$name-phone-dark", "$PHONE-night-420dpi", 1f, screen))
                add(arrayOf("$name-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, screen))
                add(arrayOf("$name-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, screen))
            }
            add(arrayOf("permission-settings", "$PHONE-notnight-420dpi", 1f, Screen.Settings))
            add(arrayOf("picked-none", "$PHONE-notnight-420dpi", 1f, Screen.NonePicked))
            add(arrayOf("permission-large-text", "en-w360dp-h800dp-420dpi", 2f, Screen.Ask))
            add(arrayOf("picked-large-text", "en-w360dp-h800dp-420dpi", 2f, Screen.Picked))
        }
    }
}
