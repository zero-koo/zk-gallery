package com.zerokoo.gallery.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.sharedPhoto
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.backGesture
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

private const val PHOTO = 1L

/** 화면이 바뀌는 도중의 모습. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ScreenChangeScreenshotTest(
    private val name: String,
    private val qualifiers: String,
) {
    private val compose = screenRule()
    private var openViewer = {}
    private var closeViewer = {}

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() = RuntimeEnvironment.setQualifiers(qualifiers)
                },
            ).around(compose)

    private fun showApp(photoIsRead: Boolean = true) {
        compose.setContent {
            GalleryTheme {
                GalleryApp(
                    photos = { _, onOpen ->
                        openViewer = { onOpen(PHOTO) }
                        ColorfulScreen()
                        Photo(Modifier.offset(40.dp, 200.dp).size(88.dp))
                    },
                    calendar = { PlaceholderScreen(R.string.calendar) },
                    day = { _, _, _ -> },
                    map = { _, _ -> },
                    place = { _, _, _ -> },
                    favorites = { _, _, _ -> },
                    trash = {},
                    albums = { _, _ -> },
                    album = { _, _, _ -> },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> },
                    viewer = { _, onBack ->
                        closeViewer = onBack
                        Box(Modifier.fillMaxSize().background(Color.Black), Alignment.Center) {
                            if (photoIsRead) Photo(Modifier.fillMaxWidth(0.6f).aspectRatio(1f), isOneImage = true)
                        }
                    },
                )
            }
        }
        compose.waitForIdle()
    }

    /** 격자의 칸은 바탕과 사진을 겹쳐 그린다. 옅어지는 동안 바탕이 비치면 안 된다. */
    @Composable
    private fun Photo(
        modifier: Modifier = Modifier,
        isOneImage: Boolean = false,
    ) = Box(
        modifier
            .sharedPhoto(PHOTO, isOneImage)
            .then(if (isOneImage) Modifier else Modifier.background(Color.Cyan))
            .background(Brush.verticalGradient(listOf(Color.Yellow, Color.Magenta))),
    )

    private fun tab(label: String) = compose.onNode(hasText(label) and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)

    /** 바꾼 뒤로 [frames] 만큼 그린 화면을 찍는다. */
    private fun captureAfter(
        frames: Int,
        change: String,
    ) {
        repeat(frames) { compose.mainClock.advanceTimeByFrame() }
        captureScreenRoboImage("src/test/snapshots/change-$change-$name.png")
    }

    private fun onUi(change: () -> Unit) {
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread(change)
    }

    @Test
    fun `leaving a tab`() {
        showApp()
        tab("달력")
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        tab("사진")
        captureAfter(4, "tab-out")
        captureAfter(8, "tab-in")
    }

    @Test
    fun `opening the viewer`() {
        showApp()
        onUi { openViewer() }
        captureAfter(8, "viewer-open")
    }

    @Test
    fun `the tile stays while the opened photo is being read`() {
        showApp(photoIsRead = false)
        onUi { openViewer() }
        captureAfter(8, "viewer-reading")
    }

    @Test
    fun `closing the viewer`() {
        showApp()
        compose.runOnUiThread { openViewer() }
        compose.waitForIdle()
        onUi { closeViewer() }
        captureAfter(8, "viewer-close")
    }

    @Test
    fun `previewing back from the viewer`() {
        showApp()
        compose.runOnUiThread { openViewer() }
        compose.waitForIdle()
        val back = compose.activity.onBackPressedDispatcher

        onUi { back.dispatchOnBackStarted(backGesture(0f)) }
        compose.runOnUiThread { back.dispatchOnBackProgressed(backGesture(0.4f)) }
        captureAfter(4, "back-preview")
    }

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices(): List<Array<String>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi"),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi"),
            )
    }
}
