package com.zerokoo.gallery.feature.grid

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.github.takahirom.roborazzi.captureRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class DeleteDialogScreenshotTest {

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun capture(name: String, all: Boolean, count: Int) {
        compose.setContent { GalleryTheme { DeleteDialog(all, count, onDelete = {}, onDismiss = {}) } }
        compose.onNode(isDialog()).captureRoboImage("src/test/snapshots/delete-dialog-$name.png")
    }

    @Test
    @Config(qualifiers = "ko-rKR-w411dp-h914dp-notnight-420dpi")
    fun selected() = capture("selected-light", all = false, count = 12)

    @Test
    @Config(qualifiers = "ko-rKR-w411dp-h914dp-night-420dpi")
    fun all() = capture("all-dark", all = true, count = 2_332)

    @Test
    @Config(qualifiers = "ko-rKR-w880dp-h960dp-notnight-420dpi")
    fun unfolded() = capture("all-unfolded", all = true, count = 2_332)

    @Test
    @Config(qualifiers = "en-w360dp-h800dp-notnight-420dpi", fontScale = 2f)
    fun largeText() = capture("selected-large-text", all = false, count = 1)
}
