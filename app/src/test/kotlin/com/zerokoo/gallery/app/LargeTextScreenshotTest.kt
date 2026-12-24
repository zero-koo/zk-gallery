package com.zerokoo.gallery.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.theme.GalleryTheme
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
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `menu labels stay on one line`() {
        compose.setContent { GalleryTheme { GalleryApp(photos = { _, _ -> PlaceholderScreen(R.string.photos) }, viewer = { _, _ -> }) } }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/menu-large-text.png")
    }
}
