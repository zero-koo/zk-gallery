package com.zerokoo.gallery.app

import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performClick
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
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
class GalleryAppScreenshotTest(private val name: String, private val qualifiers: String) {

    private val compose = screenRule()

    // 크기와 테마는 액티비티가 뜨기 전에 정해야 한다.
    @get:Rule
    val rules: RuleChain = RuleChain
        .outerRule(object : ExternalResource() {
            override fun before() = RuntimeEnvironment.setQualifiers(qualifiers)
        })
        .around(compose)

    @Test
    fun menu() {
        compose.setContent { GalleryTheme { PlaceholderApp() } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/menu-$name.png")
    }

    @Test
    fun more() {
        compose.setContent { GalleryTheme { PlaceholderApp() } }
        compose.onNode(hasText("더보기") and isSelectable()).performClick()
        compose.waitForIdle()
        // 화면 전체를 찍으면 맥에서 두 창을 겹칠 때 빈 픽셀이 생겨 CI 와 어긋난다. 판의 창만 찍는다.
        compose.onNode(isDialog()).captureRoboImage("src/test/snapshots/more-$name.png")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices(): List<Array<String>> = listOf(
            arrayOf("phone-light", "$PHONE-notnight-420dpi"),
            arrayOf("phone-dark", "$PHONE-night-420dpi"),
            arrayOf("folded-light", "$FOLDED-notnight-420dpi"),
            arrayOf("folded-dark", "$FOLDED-night-420dpi"),
            arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi"),
            arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi"),
        )
    }
}
