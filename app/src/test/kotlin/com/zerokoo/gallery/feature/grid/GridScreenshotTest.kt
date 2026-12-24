package com.zerokoo.gallery.feature.grid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.performScrollToIndex
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.app.GalleryApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.photosByMonth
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
class GridScreenshotTest(private val name: String, private val qualifiers: String, private val fontScale: Float, private val case: Case) {

    /** [scrollTo] 는 처음에 넘겨 둘 자리다. */
    enum class Case(val state: GridUiState, val scrollTo: Int = 0) {
        Top(GridUiState(GridItems(PHOTOS))),
        Scrolled(GridUiState(GridItems(PHOTOS)), scrollTo = 14),
        Indexing(GridUiState(GridItems(PHOTOS), indexPercent = 42)),
        Empty(GridUiState(GridItems(photosByMonth()))),
    }

    private val compose = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(object : ExternalResource() {
            override fun before() {
                RuntimeEnvironment.setQualifiers(qualifiers)
                RuntimeEnvironment.setFontScale(fontScale)
            }
        })
        .around(DrawnPhotos(broken = setOf(BROKEN)))
        .around(compose)

    @Test
    fun grid() {
        compose.setContent {
            GalleryTheme {
                GalleryApp(photos = { GridContent(case.state, partialAccess = false, onPickPhotos = {}, onOpenCamera = {}) })
            }
        }
        if (case.scrollTo > 0) compose.onNode(hasScrollToIndexAction()).performScrollToIndex(case.scrollTo)
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/grid-$name.png")
    }

    companion object {
        private val PHOTOS = photosByMonth(
            null to 2, YearMonth.of(2026, 6) to 8, YearMonth.of(2026, 5) to 40, YearMonth.of(2026, 4) to 40,
        )
        private const val BROKEN = 84L
        private const val PHONE = "ko-rKR-w411dp-h914dp"
        private const val UNFOLDED = "ko-rKR-w880dp-h960dp"

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> = listOf(
            arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, Case.Top),
            arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, Case.Scrolled),
            arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Scrolled),
            arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Top),
            arrayOf("indexing", "$PHONE-notnight-420dpi", 1f, Case.Indexing),
            arrayOf("empty", "$PHONE-notnight-420dpi", 1f, Case.Empty),
            arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Indexing),
        )
    }
}
