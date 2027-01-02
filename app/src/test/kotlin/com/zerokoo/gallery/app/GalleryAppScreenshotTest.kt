package com.zerokoo.gallery.app

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.data.model.AdFree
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
class GalleryAppScreenshotTest(
    private val name: String,
    private val qualifiers: String,
) {
    private val compose = screenRule()

    // 크기와 테마는 액티비티가 뜨기 전에 정해야 한다.
    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() = RuntimeEnvironment.setQualifiers(qualifiers)
                },
            ).around(compose)

    @Test
    fun menu() {
        compose.setContent { GalleryTheme { PlaceholderApp(photos = { ColorfulScreen() }) } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/menu-$name.png")
    }

    @Test
    fun more() {
        compose.setContent { GalleryTheme { PlaceholderApp(photos = { ColorfulScreen() }) } }
        compose.onNode(hasContentDescription("더보기") and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/more-$name.png")
    }

    @Test
    fun ad() {
        compose.setContent { GalleryTheme { PlaceholderApp(adFree = AdFree.NotOwned, photos = { ColorfulScreen() }) } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/ad-$name.png")
    }

    /** 광고가 오지 않았거나 샀는지 아직 모를 때. 목록을 넘겨 짙어진 제목과 광고의 자리가 같은 색이어야 한다. */
    @Test
    fun adSpace() {
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(adFree = AdFree.Unchecked, photos = { TitledScreen("달력", scrolled = true) { _, _ -> } })
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/ad-space-$name.png")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices(): List<Array<String>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi"),
                arrayOf("phone-dark", "$PHONE-night-420dpi"),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi"),
                arrayOf("folded-dark", "$FOLDED-night-420dpi"),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi"),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi"),
            )
    }
}
