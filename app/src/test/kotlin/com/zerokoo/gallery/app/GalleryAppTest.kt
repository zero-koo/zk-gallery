package com.zerokoo.gallery.app

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.shouldBe
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private const val PHONE = "w411dp-h914dp-420dpi"

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "en-$PHONE")
class GalleryAppTest {
    @get:Rule
    val compose = screenRule()

    @Before
    fun showApp() {
        compose.setContent { GalleryTheme { PlaceholderApp() } }
    }

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    /** 더보기는 글 없이 아이콘만 있다. */
    private fun menu(label: String) = compose.onNode((hasText(label) or hasContentDescription(label)) and isSelectable())

    private fun openFromMore(label: String) {
        menu("More").performClick()
        compose.onNode(hasText(label) and button).performClick()
        compose.waitForIdle()
    }

    private fun pressBack() {
        Espresso.pressBackUnconditionally()
        compose.waitForIdle()
    }

    /** 메뉴와 판을 뺀 화면의 제목. */
    private fun assertScreen(title: String) {
        compose.onNode(hasText(title) and !isSelectable() and !button).assertExists()
    }

    @Test
    fun `starts at photos`() {
        menu("Photos").assertIsSelected()
        assertScreen("Photos")
    }

    @Test
    fun `back from any tab goes to photos, and back from photos leaves the app`() {
        listOf("Calendar", "Map", "Albums").forEach { tab ->
            menu(tab).performClick()
            menu(tab).assertIsSelected()
            assertScreen(tab)
        }

        pressBack()
        menu("Photos").assertIsSelected()
        assertScreen("Photos")
        compose.activity.isFinishing shouldBe false

        pressBack()
        compose.activity.isFinishing shouldBe true
    }

    @Test
    fun `back closes the more panel and stays where it was opened`() {
        menu("Calendar").performClick()
        menu("More").performClick()
        compose.onNode(hasText("Favorites") and button).assertExists()

        pressBack()

        compose.onNode(hasText("Favorites") and button).assertDoesNotExist()
        assertScreen("Calendar")
    }

    @Test
    fun `every item of the more panel opens its screen, and back returns to where more was opened`() {
        menu("Calendar").performClick()
        listOf("Favorites", "Trash", "Settings", "About").forEach { item ->
            openFromMore(item)
            menu("More").assertIsSelected()
            assertScreen(item)
        }

        compose.onNodeWithContentDescription("Back").performClick()

        menu("Calendar").assertIsSelected()
        assertScreen("Calendar")
    }

    @Test
    fun `a tab shows its own screen after a more screen was opened over it`() {
        menu("Calendar").performClick()
        openFromMore("Favorites")
        menu("Photos").performClick()
        assertScreen("Photos")

        menu("Calendar").performClick()

        menu("Calendar").assertIsSelected()
        assertScreen("Calendar")
    }

    @Test
    fun `a day opened from the calendar belongs to the calendar, and back returns to it`() {
        menu("Calendar").performClick()
        compose.onNodeWithText("open 2026-01-14").performClick()
        compose.onNodeWithText("the day").assertExists()
        menu("Calendar").assertIsSelected()

        menu("Photos").performClick()
        menu("Calendar").performClick()
        compose.onNodeWithText("the day").performClick()

        assertScreen("Calendar")
        pressBack()
        assertScreen("Photos")
    }

    @Test
    fun `the menu pressed again returns to the first screen of its tab`() {
        menu("Calendar").performClick()
        compose.onNodeWithText("open 2026-01-14").performClick()

        menu("Calendar").performClick()

        assertScreen("Calendar")
        compose.onNodeWithText("the day").assertDoesNotExist()
        menu("Calendar").performClick()
        assertScreen("Calendar")

        menu("Albums").performClick()
        compose.onNodeWithText("open the trip").performClick()
        compose.onNodeWithText("pick a cover").performClick()
        menu("Albums").performClick()
        assertScreen("Albums")
        pressBack()
        assertScreen("Photos")
    }

    @Test
    fun `an album and its cover belong to the albums, and back returns one step`() {
        menu("Albums").performClick()
        compose.onNodeWithText("open the trip").performClick()
        compose.onNodeWithText("pick a cover").performClick()
        compose.onNodeWithText("the cover").assertExists()
        menu("Albums").assertIsSelected()

        compose.onNodeWithText("the cover").performClick()
        compose.onNodeWithText("the trip").assertExists()
        pressBack()
        assertScreen("Albums")
        pressBack()
        assertScreen("Photos")
    }

    @Test
    fun `a place opened from the map belongs to the map, and back returns to it`() {
        menu("Map").performClick()
        compose.onNodeWithText("open the place").performClick()
        compose.onNodeWithText("the place").assertExists()
        menu("Map").assertIsSelected()

        compose.onNodeWithText("the place").performClick()
        assertScreen("Map")
        pressBack()
        assertScreen("Photos")
    }

    @Test
    fun `an empty album leads to the photos, and the album is still there afterwards`() {
        menu("Albums").performClick()
        compose.onNodeWithText("open the trip").performClick()
        compose.onNodeWithText("show photos").performClick()
        menu("Photos").assertIsSelected()
        assertScreen("Photos")

        menu("Albums").performClick()
        compose.onNodeWithText("the trip").assertExists()
    }

    @Test
    @Config(qualifiers = "en-w932dp-h704dp-420dpi")
    fun `on a wide screen the menu stays at the bottom left and more at the bottom right`() {
        menu("Photos").getBoundsInRoot().run {
            left shouldBeLessThan 40.dp
            top shouldBeGreaterThan 580.dp
        }
        menu("More").getBoundsInRoot().run {
            right shouldBeGreaterThan 890.dp
            top shouldBeGreaterThan 580.dp
        }
    }

    @Test
    @Config(qualifiers = "en-w228dp-h500dp-420dpi")
    fun `in a very narrow window the menu does not run into the more button`() {
        menu("Albums").getBoundsInRoot().right shouldBeLessThan menu("More").getBoundsInRoot().left
    }

    @Test
    fun `pressing outside closes the more panel without pressing what is behind it`() {
        menu("Calendar").performClick()
        val day =
            compose
                .onNodeWithText("open 2026-01-14")
                .fetchSemanticsNode()
                .boundsInRoot.center
        menu("More").performClick()
        compose.onRoot().performTouchInput { click(day) }
        compose.onNode(hasText("Favorites") and button).assertDoesNotExist()
        assertScreen("Calendar")
        compose.onNodeWithText("the day").assertDoesNotExist()
    }

    @Test
    fun `an open more panel hides the screen behind it from screen readers`() {
        menu("More").performClick()
        compose.onNode(hasText("Photos") and !isSelectable() and !button).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "ko-rKR-$PHONE")
    fun `labels are korean on a korean device`() {
        listOf("사진", "달력", "지도", "앨범").forEach { tab ->
            menu(tab).performClick()
            assertScreen(tab)
        }
        menu("더보기").performClick()
        listOf("즐겨찾기", "휴지통", "설정", "앱 정보").forEach {
            compose.onNode(hasText(it) and button).assertExists()
        }
    }
}
