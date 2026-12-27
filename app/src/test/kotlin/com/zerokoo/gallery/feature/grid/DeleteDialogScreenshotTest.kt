package com.zerokoo.gallery.feature.grid

import androidx.compose.ui.test.isDialog
import com.github.takahirom.roborazzi.captureRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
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
    @get:Rule val compose = screenRule()

    private fun capture(
        name: String,
        all: Boolean,
        count: Int,
    ) {
        compose.setContent { GalleryTheme { DeleteDialog(all, count, onDelete = {}, onDismiss = {}) } }
        compose.onNode(isDialog()).captureRoboImage("src/test/snapshots/delete-dialog-$name.png")
    }

    @Test
    @Config(qualifiers = "$PHONE-notnight-420dpi")
    fun selected() = capture("selected-light", all = false, count = 12)

    @Test
    @Config(qualifiers = "$PHONE-night-420dpi")
    fun all() = capture("all-dark", all = true, count = 2_332)

    @Test
    @Config(qualifiers = "$UNFOLDED-notnight-420dpi")
    fun unfolded() = capture("all-unfolded", all = true, count = 2_332)

    @Test
    @Config(qualifiers = "en-w360dp-h800dp-notnight-420dpi", fontScale = 2f)
    fun largeText() = capture("selected-large-text", all = false, count = 1)

    @Test
    @Config(qualifiers = SPANISH, fontScale = 2f)
    fun largeTextSpanish() = capture("all-large-text-spanish", all = true, count = 2_332)
}
