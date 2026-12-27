package com.zerokoo.gallery.app

import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowInsetsControllerCompat
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.feature.viewer.ViewerWindow
import com.zerokoo.gallery.support.backGesture
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 화면이 바뀌는 동안 프레임마다 두 화면의 단추를 누른다. 화면마다 단추의 높이가 달라 서로 겹치지 않는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h914dp-420dpi")
class ScreenChangeTest {
    @get:Rule
    val compose = screenRule()

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private val pressed = mutableListOf<Shown>()

    /** 스크롤하는 격자처럼 빈 곳까지 누름을 받는 화면. 위에 있으면 아래의 화면을 가리고, 받지 않는 화면은 빈 곳의 누름이 아래로 샌다. */
    private var covering by mutableStateOf<Shown?>(null)

    private enum class Shown {
        Photos,
        Calendar,
        Albums,
        Album,
        Favorites,
        Trash,
        Viewer,
        ;

        val label get() = "press $name"
    }

    @Before
    fun showApp() {
        compose.setContent {
            GalleryTheme {
                GalleryApp(
                    photos = { _, onOpen -> Screen(Shown.Photos, "open the photo" to { onOpen(1L) }) },
                    calendar = { Screen(Shown.Calendar) },
                    day = { _, _, _ -> },
                    map = { _, _ -> },
                    place = { _, _, _ -> },
                    favorites = { _, _, onBack -> Screen(Shown.Favorites, "leave" to onBack) },
                    trash = { onBack -> Screen(Shown.Trash, "leave" to onBack) },
                    albums = { onOpenAlbum, _ ->
                        Screen(Shown.Albums, "open the trip" to { onOpenAlbum(AlbumKey(AlbumKind.Manual, 7L), "trip") })
                    },
                    album = { _, _, links -> Screen(Shown.Album, "leave" to links.onBack, "show photos" to links.onShowPhotos) },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> },
                    viewer = { _, onBack ->
                        ViewerWindow(barsShown = true)
                        Screen(Shown.Viewer, "leave" to onBack)
                    },
                )
            }
        }
    }

    @Composable
    private fun Screen(
        shown: Shown,
        vararg links: Pair<String, () -> Unit>,
    ) = Box(Modifier.fillMaxSize().background(Color.White).then(if (shown == covering) Modifier.pointerInput(Unit) {} else Modifier)) {
        Column { links.forEach { (name, onClick) -> TextButton(onClick) { Text(name) } } }
        TextButton({ pressed += shown }, Modifier.offset(y = 160.dp + 64.dp * shown.ordinal)) { Text(shown.label) }
    }

    private fun button(of: Shown) = compose.onNodeWithText(of.label)

    private fun Shown.isThere() = compose.onAllNodes(hasText(label)).fetchSemanticsNodes().isNotEmpty()

    private fun menu(label: String) = compose.onNode((hasText(label) or hasContentDescription(label)) and isSelectable())

    private fun tab(tab: Tab) = menu(tab.name).performClick()

    private fun more(item: String) {
        menu("More").performClick()
        compose.onNode(hasText(item) and button).performClick()
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
    }

    private fun SemanticsNodeInteraction.center() = fetchSemanticsNode().boundsInRoot.center

    private fun tapAt(place: Offset) {
        compose.onRoot().performTouchInput { click(place) }
    }

    private val back get() = compose.activity.onBackPressedDispatcher

    /** [change] 를 하면 [from] 이 [to] 로 바뀐다. 다 바뀔 때까지 [to] 의 단추는 누를 때마다 눌리고 [from] 의 것은 눌리지 않는다. */
    private fun assertChange(
        from: Shown,
        to: Shown,
        prepare: () -> Unit = {},
        change: () -> Unit,
    ) {
        covering = from
        compose.waitForIdle()
        val old = button(from).center()
        prepare()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        change()
        while (!to.isThere()) compose.mainClock.advanceTimeByFrame()
        val new = button(to).center()
        var frames = 0
        while (from.isThere()) {
            tapAt(new)
            tapAt(old)
            compose.mainClock.advanceTimeByFrame()
            frames++
        }
        frames shouldBeGreaterThan 5
        pressed.groupingBy { it }.eachCount() shouldBe mapOf(to to frames)
    }

    @Test
    fun `to another tab`() = assertChange(Shown.Photos, Shown.Calendar) { tab(Tab.Calendar) }

    @Test
    fun `from another tab to the photos`() {
        tab(Tab.Calendar)
        assertChange(Shown.Calendar, Shown.Photos) { tab(Tab.Photos) }
    }

    @Test
    fun `from an empty album to the photos`() {
        tab(Tab.Albums)
        press("open the trip")
        assertChange(Shown.Album, Shown.Photos) { press("show photos") }
    }

    @Test
    fun `into an album`() {
        tab(Tab.Albums)
        assertChange(Shown.Albums, Shown.Album) { press("open the trip") }
    }

    @Test
    fun `out of an album`() {
        tab(Tab.Albums)
        press("open the trip")
        assertChange(Shown.Album, Shown.Albums) { press("leave") }
    }

    @Test
    fun `into a screen of more`() {
        more("Trash")
        assertChange(Shown.Trash, Shown.Favorites, prepare = { menu("More").performClick() }) {
            compose.onNode(hasText("Favorites") and button).performClick()
        }
    }

    @Test
    fun `out of a screen of more`() {
        more("Trash")
        assertChange(Shown.Trash, Shown.Photos) { press("leave") }
    }

    @Test
    fun `into the viewer`() = assertChange(Shown.Photos, Shown.Viewer) { press("open the photo") }

    @Test
    fun `out of the viewer`() {
        press("open the photo")
        assertChange(Shown.Viewer, Shown.Photos) { press("leave") }
    }

    @Test
    fun `a photo opened while the viewer closes keeps the window of the viewer`() {
        val window = compose.activity.window
        val bars = WindowInsetsControllerCompat(window, window.decorView)

        fun look() = (window.attributes.flags and FLAG_SECURE != 0) to bars.isAppearanceLightStatusBars
        val atGrid = look()
        press("open the photo")
        compose.waitForIdle()
        val atViewer = look()
        compose.mainClock.autoAdvance = false
        press("leave")
        while (!Shown.Photos.isThere()) compose.mainClock.advanceTimeByFrame()
        press("open the photo")
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        look() shouldBe atViewer

        press("leave")
        compose.waitForIdle()
        look() shouldBe atGrid
        atViewer shouldNotBe atGrid
    }

    @Test
    fun `the more panel is not pressed while it closes`() {
        menu("More").performClick()
        val settings = compose.onNode(hasText("Settings") and button).center()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasText("Trash") and button).performClick()
        while (!Shown.Trash.isThere()) compose.mainClock.advanceTimeByFrame()
        while (compose.onAllNodes(hasText("Settings") and button).fetchSemanticsNodes().isNotEmpty()) {
            tapAt(settings)
            compose.mainClock.advanceTimeByFrame()
        }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        Shown.Trash.isThere() shouldBe true
    }

    @Test
    fun `a button held while its screen leaves is not pressed when let go`() {
        more("Trash")
        button(Shown.Trash).performTouchInput { down(center) }
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { back.onBackPressed() }
        repeat(3) { compose.mainClock.advanceTimeByFrame() }
        Shown.Trash.isThere() shouldBe true

        compose.onRoot().performTouchInput { up() }

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        pressed.shouldBeEmpty()
    }

    @Test
    fun `the viewer keeps its touches while back is previewed and given up`() {
        press("open the photo")
        compose.waitForIdle()
        val viewer = button(Shown.Viewer).center()
        compose.mainClock.autoAdvance = false

        compose.runOnUiThread { back.dispatchOnBackStarted(backGesture(0f)) }
        compose.runOnUiThread { back.dispatchOnBackProgressed(backGesture(0.5f)) }
        while (!Shown.Photos.isThere()) compose.mainClock.advanceTimeByFrame()
        val photos = button(Shown.Photos).center()
        tapAt(viewer)
        tapAt(photos)
        compose.runOnUiThread { back.dispatchOnBackCancelled() }
        var taps = 1
        while (Shown.Photos.isThere()) {
            tapAt(viewer)
            tapAt(photos)
            compose.mainClock.advanceTimeByFrame()
            taps++
        }
        taps shouldBeGreaterThan 5
        pressed.groupingBy { it }.eachCount() shouldBe mapOf(Shown.Viewer to taps)
    }
}
