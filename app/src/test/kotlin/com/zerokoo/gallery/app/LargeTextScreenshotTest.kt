package com.zerokoo.gallery.app

import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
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
    fun `menu labels stay on one line`() {
        compose.setContent { GalleryTheme { PlaceholderApp() } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/menu-large-text.png")
    }
}
