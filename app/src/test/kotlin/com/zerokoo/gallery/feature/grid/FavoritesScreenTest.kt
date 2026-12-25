package com.zerokoo.gallery.feature.grid

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoAlbumPicker
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

/** 2026년 6월 1일부터 하루 한 장씩 다섯 장이 있고, 번호가 날짜다. 1, 2, 4일에 별이 있다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class FavoritesScreenTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val settings = FakeGridSettings()
    private val source =
        FakeMediaStorePhotoSource().apply {
            setPhotos((1L..5L).map { photo(it, dateTakenUtc = Instant.parse("2026-06-0${it}T12:00:00Z").toEpochMilli()) })
        }
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }

    @Before
    fun show() {
        runBlocking { favorites.addAll(listOf(1L, 2L, 4L)) }
        val photos = PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
        val selecting = SelectionViewModel(SavedStateHandle(), photos, favorites, NoTrash, HiddenPhotos(source))
        val viewModel = FavoritesViewModel(photos, favorites, settings)
        compose.setContent {
            GalleryTheme {
                FavoritesScreen(
                    viewedId = null,
                    onOpen = {},
                    onBack = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        waitForDays(4, 2, 1)
    }

    private fun shownDays(): List<Int> =
        compose
            .onAllNodes(hasContentDescription("일 사진", substring = true))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }
            .map { Regex("(\\d+)일").find(it)!!.groupValues[1].toInt() }

    private fun waitForDays(vararg days: Int) = compose.waitUntil(5_000L) { shownDays() == days.toList() }

    private fun longPress(day: Int) = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진, 즐겨찾기").performTouchInput { longClick() }

    @Test
    fun `a star given is shown and one taken leaves at once`() {
        runBlocking { favorites.add(5L) }
        waitForDays(5, 4, 2, 1)
        runBlocking { favorites.remove(2L) }
        waitForDays(5, 4, 1)
    }

    @Test
    fun `taking the star off the selected photos takes them out and ends the selection`() {
        longPress(4)
        compose.onNodeWithContentDescription("2026년 6월 1일 사진, 즐겨찾기").performClick()
        compose.onNode(hasText("즐겨찾기") and isToggleable()).performClick()
        waitForDays(2)
        compose.onNodeWithText("즐겨찾기").assertExists()
    }

    @Test
    fun `a favorite in the trash is not shown but keeps its star, so it comes back when restored`() {
        source.mutate(4L) { it.copy(isTrashed = true) }
        source.markChanged()
        waitForDays(2, 1)
        source.mutate(4L) { it.copy(isTrashed = false) }
        source.markChanged()
        waitForDays(4, 2, 1)
    }

    @Test
    fun `without favorites it tells where they come from`() {
        runBlocking { favorites.removeAll(listOf(1L, 2L, 4L)) }
        compose.waitUntil(5_000L) { compose.onNodeWithText("별을 누른 사진이 여기 모여요").isDisplayed() }
        shownDays() shouldBe emptyList()
    }
}
