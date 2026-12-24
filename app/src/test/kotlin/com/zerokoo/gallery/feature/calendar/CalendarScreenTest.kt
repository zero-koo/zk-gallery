package com.zerokoo.gallery.feature.calendar

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToKey
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Collections

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class CalendarScreenTest {

    @get:Rule(order = 0) val drawn = DrawnPhotos()
    @get:Rule(order = 0) val room = InMemoryRoomRule()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    private val zones = MutableStateFlow<ZoneId>(ZoneId.of("Asia/Seoul"))
    private val monthsRead: MutableSet<YearMonth> = Collections.synchronizedSet(HashSet())
    private val opened = mutableListOf<LocalDate?>()
    private var shown by mutableStateOf(true)
    @Volatile private var readsHang = false

    private fun add(vararg photos: Pair<Long, String?>) = runBlocking {
        room.db.photoIndexDao().upsertAll(
            photos.map { (id, taken) -> PhotoIndexEntity(id, taken?.let { Instant.parse(it).toEpochMilli() }, 1L, 1L) },
        )
    }

    private fun show(waitFor: String = "2026년 1월 20일 화요일, 사진 없음") {
        val now = FixedTimeProvider(Clock.fixed(Instant.parse("2026-01-20T00:00:00Z"), ZoneOffset.UTC))
        val repository = CalendarRepositoryImpl(room.db.photoIndexDao(), now, zones)
        val viewModel = CalendarViewModel(object : CalendarRepository by repository {
            override fun daysFlow(month: YearMonth): Flow<Map<LocalDate, DayBucket>> =
                repository.daysFlow(month).onStart { monthsRead += month; if (readsHang) awaitCancellation() }
        })
        compose.setContent { GalleryTheme { if (shown) CalendarScreen({ opened += it }, viewModel) } }
        waitFor(waitFor)
    }

    private fun waitFor(description: String) =
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `a day reads its date and count, and opens`() {
        add(1L to "2026-01-13T23:00:00Z", 2L to "2026-01-14T03:00:00Z", 3L to "2026-01-15T03:00:00Z")
        show()

        waitFor("2026년 1월 14일 수요일, 사진 2장")
        compose.onNodeWithContentDescription("2026년 1월 14일 수요일, 사진 2장").assertHasClickAction().performClick()
        compose.onNodeWithContentDescription("2026년 1월 15일 목요일, 사진 1장").assertHasClickAction()
        compose.onNodeWithContentDescription("2026년 1월 13일 화요일, 사진 없음").assertHasNoClickAction()

        opened shouldBe listOf(LocalDate.of(2026, 1, 14))
    }

    @Test
    fun `days move to another date when the time zone changes`() {
        add(1L to "2026-01-13T23:00:00Z")
        show()
        waitFor("2026년 1월 14일 수요일, 사진 1장")

        zones.value = ZoneOffset.UTC

        waitFor("2026년 1월 13일 화요일, 사진 1장")
        compose.onNodeWithContentDescription("2026년 1월 14일 수요일, 사진 없음").assertExists()
    }

    @Test
    fun `photos without a date appear above everything, even when they come later`() {
        show()
        compose.onNodeWithText("날짜 모름").assertDoesNotExist()

        add(1L to null, 2L to null)

        compose.waitUntil(5_000L) { compose.waitForIdle(); compose.onAllNodesWithText("날짜 모름").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("날짜 모름").assertHasClickAction().performClick()
        compose.onNodeWithText("2장", substring = true).assertExists()
        opened shouldBe listOf(null)
    }

    @Test
    fun `only the months that are seen are read`() {
        add(1L to "1986-03-02T03:00:00Z")
        show()

        monthsRead shouldContain YearMonth.of(2026, 1)
        monthsRead.size shouldBeLessThan 6

        compose.onNode(hasScrollToIndexAction()).performScrollToKey("1986-03")

        waitFor("1986년 3월 2일 일요일, 사진 1장")
        monthsRead.size shouldBeLessThan 12
        monthsRead shouldNotContain YearMonth.of(2000, 1)
    }

    @Test
    fun `a day that is not read yet does not say it has no photos`() {
        readsHang = true
        show(waitFor = "2026년 1월 14일 수요일")
        compose.onNodeWithContentDescription("사진 없음", substring = true).assertDoesNotExist()
    }

    @Test
    fun `coming back shows the photos before they are read again`() {
        add(1L to "2026-01-14T03:00:00Z")
        show()
        waitFor("2026년 1월 14일 수요일, 사진 1장")

        shown = false
        compose.waitForIdle()
        readsHang = true
        shown = true
        compose.waitForIdle()

        compose.onNodeWithContentDescription("2026년 1월 14일 수요일, 사진 1장").assertExists()
    }
}
