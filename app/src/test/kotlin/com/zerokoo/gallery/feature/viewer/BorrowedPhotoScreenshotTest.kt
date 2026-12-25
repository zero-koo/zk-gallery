package com.zerokoo.gallery.feature.viewer

import androidx.core.net.toUri
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.DrawnDecoder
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
class BorrowedPhotoScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val address: String?,
) {
    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() = RuntimeEnvironment.setQualifiers(qualifiers)
                },
            ).around(compose)

    @Test
    fun borrowed() {
        compose.setContent {
            GalleryTheme {
                if (address == null) {
                    UnopenablePhotoScreen(onBack = {})
                } else {
                    BorrowedPhotoContent(
                        uri = address.toUri(),
                        decoder = DrawnDecoder(broken = setOf(5L)),
                        barsShown = true,
                        onToggleBars = {},
                        onShare = {},
                        onBack = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        captureScreenRoboImage("src/test/snapshots/borrowed-$name.png")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any?>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", "content://other.app/9"),
                arrayOf("phone-dark", "$PHONE-night-420dpi", "content://other.app/8"),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", "content://other.app/9"),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", "content://other.app/9"),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", "content://other.app/8"),
                arrayOf("broken", "$PHONE-notnight-420dpi", "content://other.app/5"),
                arrayOf("not-openable", "$PHONE-notnight-420dpi", null),
                arrayOf("not-openable-unfolded", "$UNFOLDED-night-420dpi", null),
            )
    }
}
