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
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.screenRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "en-w360dp-h800dp-420dpi", fontScale = 2f)
class LargeTextScreenshotTest {
    @get:Rule
    val compose = screenRule()

    @Test
    fun `menu labels stay on one line`() = captureMenu("menu-large-text")

    @Test
    @Config(qualifiers = "en-w228dp-h500dp-420dpi")
    fun `names that cannot fit are left out instead of cut`() = captureMenu("menu-narrow-large-text")

    @Test
    @Config(qualifiers = "ko-rKR-w228dp-h500dp-420dpi")
    fun `short names stay in a very narrow window`() = captureMenu("menu-narrow-large-text-ko")

    @Test
    @Config(qualifiers = SPANISH)
    fun `the longest language keeps its menu labels`() = captureMenu("menu-large-text-spanish")

    @Test
    @Config(qualifiers = SPANISH)
    fun `the word for ads fits in the space of the ad`() {
        compose.setContent {
            GalleryTheme { PlaceholderApp(adFree = AdFree.Unchecked, photos = { TitledScreen("Fotos", scrolled = true) { _, _ -> } }) }
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/ad-space-large-text-spanish.png")
    }

    @Test
    fun `the more panel grows with its text`() {
        compose.setContent { GalleryTheme { PlaceholderApp(photos = { ColorfulScreen() }) } }
        compose.onNode(hasContentDescription("More") and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/more-large-text.png")
    }

    @Test
    @Config(qualifiers = "ar-rEG-ldrtl-w475dp-h751dp-420dpi", fontScale = 1f)
    fun `the menu starts at the right in a right to left language`() = captureMenu("menu-rtl")

    private fun captureMenu(name: String) {
        compose.setContent { GalleryTheme { PlaceholderApp(photos = { ColorfulScreen() }) } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/$name.png")
    }
}
