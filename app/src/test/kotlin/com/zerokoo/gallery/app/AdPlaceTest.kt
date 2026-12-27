package com.zerokoo.gallery.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.GiveMenuRoom
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.data.model.AdFree
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 광고가 있어야 할 화면에만 있고, 사진과 단추를 밀거나 덮지 않는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-w411dp-h914dp-420dpi")
class AdPlaceTest {
    @get:Rule val compose = screenRule()

    private var adFree by mutableStateOf(AdFree.NotOwned)
    private var selecting by mutableStateOf(false)

    /** 광고가 보이는지. null 이면 광고를 두지도 않았다. */
    private var shown: Boolean? = null

    @Before
    fun showApp() {
        compose.setContent {
            GalleryTheme {
                GalleryApp(
                    photos = { _, onOpen ->
                        GiveMenuRoom(if (selecting) MenuRoom.None else MenuRoom.Full)
                        var taps by rememberSaveable { mutableIntStateOf(0) }
                        Column(Modifier.fillMaxSize()) {
                            TextButton({ taps++ }) { Text("top $taps") }
                            TextButton({ onOpen(1L) }) { Text("open") }
                        }
                    },
                    calendar = { onOpenDay -> TextButton({ onOpenDay(null) }) { Text("open the day") } },
                    day = { _, _, _ -> Text("the day") },
                    map = { _, _ -> Text("the map") },
                    place = { _, _, _ -> },
                    favorites = { _, _, _ -> Text("the favorites") },
                    trash = {},
                    albums = { onOpenAlbum, _ ->
                        TextButton({ onOpenAlbum(AlbumKey(AlbumKind.Manual, 7L), "trip") }) { Text("open the trip") }
                    },
                    album = { _, _, _ -> Text("the trip") },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> Text("the settings") },
                    viewer = { _, onBack -> Box(Modifier.fillMaxSize()) { TextButton(onBack) { Text("close") } } },
                    adFree = adFree,
                    ad = { _, isShown, modifier ->
                        shown = isShown
                        Box(modifier)
                    },
                )
            }
        }
    }

    private fun press(text: String) {
        compose.onNodeWithText(text).performClick()
        compose.waitForIdle()
    }

    private fun menu(label: String) {
        compose.onNode((hasText(label) or hasContentDescription(label)) and isSelectable()).performClick()
        compose.waitForIdle()
    }

    private fun space() = compose.onAllNodesWithTag("ad-space").fetchSemanticsNodes().size

    private fun top(text: String) =
        compose
            .onNodeWithText(text)
            .fetchSemanticsNode()
            .boundsInRoot.top

    @Test fun `ads are only on photos, calendar, and albums`() {
        shown shouldBe true
        space() shouldBe 1
        menu("Calendar")
        shown shouldBe true
        space() shouldBe 1
        press("open the day")
        shown shouldBe false
        space() shouldBe 0
        menu("Map")
        shown shouldBe false
        space() shouldBe 0
        menu("Albums")
        shown shouldBe true
        space() shouldBe 1
        press("open the trip")
        shown shouldBe false
        menu("More")
        press("Settings")
        shown shouldBe false
        space() shouldBe 0
        menu("Photos")
        shown shouldBe true
    }

    @Test fun `the ad is hidden behind an open photo`() {
        press("open")
        shown shouldBe false
        press("close")
        shown shouldBe true
    }

    @Test fun `nothing moves while selecting, but the ad is gone`() {
        val before = top("open")
        selecting = true
        compose.waitForIdle()
        shown shouldBe false
        top("open") shouldBe before
    }

    @Test fun `the ad sits exactly in its space and the screen starts under it`() {
        val space = compose.onNodeWithTag("ad-space").fetchSemanticsNode().boundsInRoot
        compose.onNodeWithTag("ad").fetchSemanticsNode().boundsInRoot shouldBe space
        top("top 0") shouldBeGreaterThanOrEqualTo space.bottom
    }

    @Test
    fun `before play answers the space is kept without an ad`() {
        val withAd = top("open")
        shown = null
        adFree = AdFree.Unchecked
        compose.waitForIdle()
        compose.onNodeWithTag("ad").assertDoesNotExist()
        shown shouldBe null
        top("open") shouldBe withAd
    }

    @Test fun `buying removes the ad and its space at once and keeps the screen as it was`() {
        press("top 0")
        adFree = AdFree.Owned
        compose.waitForIdle()
        compose.onNodeWithTag("ad").assertDoesNotExist()
        space() shouldBe 0
        compose.onNodeWithText("top 1").assertExists()
    }

    @Test
    fun `an app built without ads has neither the ad nor its space`() {
        val withAd = top("top 0")
        shown = null
        adFree = AdFree.NoAds
        compose.waitForIdle()
        listOf("Photos", "Calendar", "Albums").forEach { tab ->
            menu(tab)
            compose.onNodeWithTag("ad").assertDoesNotExist()
            space() shouldBe 0
        }
        shown shouldBe null
        menu("Photos")
        top("top 0") shouldBeLessThan withAd
    }

    @Test
    @Config(qualifiers = "en-w914dp-h411dp-land-420dpi")
    fun `a low window has no ad`() {
        shown shouldBe null
        space() shouldBe 0
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `a wide window gets the wider ad`() {
        val space = compose.onNodeWithTag("ad-space").fetchSemanticsNode()
        with(space.layoutInfo.density) { space.size.width shouldBe 468.dp.roundToPx() }
    }
}
