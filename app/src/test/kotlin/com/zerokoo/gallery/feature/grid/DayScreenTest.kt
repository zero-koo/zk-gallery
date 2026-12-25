package com.zerokoo.gallery.feature.grid

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoAlbumPicker
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class DayScreenTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val settings = FakeGridSettings()
    private val hidden = HiddenPhotos(FakeMediaStorePhotoSource())
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private var backs = 0

    private fun add(
        ids: LongRange,
        taken: String?,
    ) = runBlocking {
        room.db.photoIndexDao().upsertAll(ids.map { PhotoIndexEntity(it, taken?.let(Instant::parse)?.toEpochMilli(), 1L, 1L) })
    }

    private fun show(day: String?) {
        val calendar =
            CalendarRepositoryImpl(
                room.db.photoIndexDao(),
                DefaultTimeProvider,
                flowOf(ZoneId.of("Asia/Seoul")),
                flowOf(Unit),
                flowOf(emptySet()),
            )
        val photos =
            PhotoRepositoryImpl(FakeMediaStorePhotoSource(), room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneId.of("Asia/Seoul")))
        val selecting = SelectionViewModel(SavedStateHandle(), photos, favorites, NoTrash, hidden)
        val viewModel = DayViewModel(SavedStateHandle(mapOf("day" to day)), calendar, favorites, settings)
        compose.setContent {
            GalleryTheme {
                DayScreen(
                    viewedId = null,
                    onOpen = {},
                    onBack = { backs++ },
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
    }

    private val scrolled
        get() =
            compose
                .onNode(hasScrollToIndexAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.VerticalScrollAxisRange]
                .value()

    private fun waitForPhotos(
        description: String,
        count: Int,
    ) = compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().size == count }

    @Test
    fun `only the photos of that day are shown, under its date`() {
        add(1L..2L, "2026-01-13T23:00:00Z")
        add(3L..4L, "2026-01-14T14:59:59Z")
        add(5L..6L, "2026-01-14T15:00:00Z")

        show("2026-01-14")

        waitForPhotos("2026년 1월 14일 사진", count = 4)
        waitForPhotos("2026년 1월 15일 사진", count = 0)
        compose.onNodeWithText("2026년 1월 14일").assertExists()
        compose.onAllNodesWithText("1월", substring = true).assertCountEquals(1)
    }

    @Test
    fun `a favorite photo has its star here too`() {
        add(1L..2L, "2026-01-14T03:00:00Z")
        runBlocking { favorites.add(1L) }
        show("2026-01-14")
        waitForPhotos("2026년 1월 14일 사진, 즐겨찾기", count = 1)
    }

    @Test
    fun `photos are selected here too, and back ends the selection before it leaves the day`() {
        add(1L..2L, "2026-01-14T03:00:00Z")
        show("2026-01-14")
        waitForPhotos("2026년 1월 14일 사진", count = 2)

        compose.onAllNodesWithContentDescription("2026년 1월 14일 사진").onFirst().performTouchInput { longClick() }
        compose.onNodeWithText("1장 고름").assertExists()

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("2026년 1월 14일").assertExists()
        backs shouldBe 0
    }

    @Test
    fun `photos without a date have their own grid`() {
        add(1L..3L, taken = null)
        add(4L..4L, "1970-01-01T00:00:00Z")

        show(day = null)

        waitForPhotos("날짜를 모르는 사진", count = 3)
        compose.onNodeWithText("날짜 모름").assertExists()
    }

    @Test
    fun `when the last photo is gone it says so and goes back`() {
        add(1L..1L, "2026-01-14T03:00:00Z")
        show("2026-01-14")
        waitForPhotos("2026년 1월 14일 사진", count = 1)

        runBlocking { room.db.photoIndexDao().deleteByIds(listOf(1L)) }

        compose.waitUntil(5_000L) { compose.onAllNodesWithText("이제 사진이 없어요").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("뒤로").performClick()
        backs shouldBe 1
    }

    @Test
    fun `a day with thousands of photos can be scrolled fast, without a month beside the handle`() {
        add(1L..3_000L, "2026-01-14T03:00:00Z")
        show("2026-01-14")
        compose.waitUntil(5_000L) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }

        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        val before = scrolled
        compose.onNodeWithTag("fast-scroller").performTouchInput {
            down(center)
            moveBy(Offset(0f, 900f))
        }
        compose.mainClock.advanceTimeBy(500L)

        scrolled shouldBeGreaterThan before * 5
        compose.onNodeWithTag("fast-scroller-month").assertDoesNotExist()
    }
}
