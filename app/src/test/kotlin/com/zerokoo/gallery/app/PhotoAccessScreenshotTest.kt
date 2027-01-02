package com.zerokoo.gallery.app

import androidx.compose.runtime.Composable
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.PhotosByDay
import com.zerokoo.gallery.feature.grid.GridContent
import com.zerokoo.gallery.feature.grid.GridItems
import com.zerokoo.gallery.feature.grid.GridUiState
import com.zerokoo.gallery.feature.permission.PermissionScreen
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.photosByDay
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
import java.time.YearMonth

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
            ).around(DrawnPhotos())
            .around(compose)

    @Test
    fun screen() {
        compose.setContent { GalleryTheme { screen.content() } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/$name.png")
    }

    enum class Screen(
        val content: @Composable () -> Unit,
    ) {
        Ask({ PermissionScreen(canAsk = true, onAllow = {}, onOpenSettings = {}) }),
        AskWithAds({ PermissionScreen(canAsk = true, onAllow = {}, onOpenSettings = {}, hasAds = true) }),
        Settings({ PermissionScreen(canAsk = false, onAllow = {}, onOpenSettings = {}) }),
        Picked({ Grid(photosByDay(YearMonth.of(2026, 6) to 5, YearMonth.of(2026, 5) to 7, perDay = 3), partialAccess = true) }),
        NonePicked({ Grid(photosByDay(), partialAccess = true) }),
    }

    companion object {
        @Composable
        private fun Grid(
            photos: PhotosByDay,
            partialAccess: Boolean,
        ) = GridContent(GridUiState(GridItems(photos)), partialAccess, onPickPhotos = {}, onOpenCamera = {}, onChooseDensity = { _, _ -> })

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            buildList {
                listOf("permission" to Screen.Ask, "picked" to Screen.Picked).forEach { (name, screen) ->
                    add(arrayOf("$name-phone-light", "$PHONE-notnight-420dpi", 1f, screen))
                    add(arrayOf("$name-phone-dark", "$PHONE-night-420dpi", 1f, screen))
                    add(arrayOf("$name-folded-light", "$FOLDED-notnight-420dpi", 1f, screen))
                    add(arrayOf("$name-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, screen))
                    add(arrayOf("$name-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, screen))
                }
                add(arrayOf("permission-settings", "$PHONE-notnight-420dpi", 1f, Screen.Settings))
                add(arrayOf("picked-none", "$PHONE-notnight-420dpi", 1f, Screen.NonePicked))
                add(arrayOf("permission-large-text", "en-w360dp-h800dp-420dpi", 2f, Screen.Ask))
                add(arrayOf("permission-ads-spanish", SPANISH, 2f, Screen.AskWithAds))
                add(arrayOf("picked-large-text", "en-w360dp-h800dp-420dpi", 2f, Screen.Picked))
            }
    }
}
