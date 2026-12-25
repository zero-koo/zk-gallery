package com.zerokoo.gallery.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import com.zerokoo.gallery.core.theme.GalleryTheme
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
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun showApp() {
        compose.setContent { GalleryTheme { PlaceholderApp() } }
    }

    private val button = SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)

    private fun menu(label: String) = compose.onNode(hasText(label) and isSelectable())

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
        listOf("Calendar", "Albums").forEach {
            menu(it).performClick()
            menu(it).assertIsSelected()
            assertScreen(it)
        }

        pressBack()
        menu("Photos").assertIsSelected()
        assertScreen("Photos")
        compose.activity.isFinishing shouldBe false

        pressBack()
        compose.activity.isFinishing shouldBe true
    }

    @Test
    fun `back closes the more sheet and stays where it was opened`() {
        menu("Calendar").performClick()
        menu("More").performClick()
        compose.onNode(hasText("Favorites") and button).assertExists()

        pressBack()

        compose.onNode(hasText("Favorites") and button).assertDoesNotExist()
        assertScreen("Calendar")
    }

    @Test
    fun `every item of the more sheet opens its screen, and back returns to where more was opened`() {
        menu("Calendar").performClick()
        listOf("Favorites", "Trash", "Settings", "About").forEach {
            openFromMore(it)
            menu("More").assertIsSelected()
            assertScreen(it)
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
    @Config(qualifiers = "en-w599dp-h960dp-420dpi")
    fun `the menu is at the bottom below the medium width`() {
        menu("Photos").getBoundsInRoot().top shouldBeGreaterThan 800.dp
    }

    @Test
    @Config(qualifiers = "en-w600dp-h960dp-420dpi")
    fun `the menu is at the side from the medium width`() {
        menu("Albums").getBoundsInRoot().right shouldBeLessThan 100.dp
    }

    @Test
    @Config(qualifiers = "ko-rKR-$PHONE")
    fun `labels are korean on a korean device`() {
        listOf("사진", "달력", "앨범").forEach {
            menu(it).performClick()
            assertScreen(it)
        }
        menu("더보기").performClick()
        listOf("즐겨찾기", "휴지통", "설정", "앱 정보").forEach {
            compose.onNode(hasText(it) and button).assertExists()
        }
    }
}
