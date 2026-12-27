package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToKey
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.ints.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldStartWith
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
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
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val zones = MutableStateFlow<ZoneId>(ZoneId.of("Asia/Seoul"))
    private val monthsRead: MutableSet<YearMonth> = Collections.synchronizedSet(HashSet())
    private val opened = mutableListOf<LocalDate?>()
    private var shown by mutableStateOf(true)
    private var width by mutableStateOf(411.dp)
    private var bottomBar by mutableStateOf(24.dp)

    @Volatile private var readsHang = false

    private fun add(vararg photos: Pair<Long, String?>) =
        runBlocking {
            room.db.photoIndexDao().upsertAll(
                photos.map { (id, taken) -> PhotoIndexEntity(id, taken?.let { Instant.parse(it).toEpochMilli() }, 1L, 1L) },
            )
        }

    private val index =
        object : IndexRepository {
            override val firstIndexPercent = MutableStateFlow<Int?>(null)
            override val rebuildPercent = flowOf(null)

            override suspend fun startFirstIndex() = Unit

            override suspend fun rebuild() = true
        }

    private fun newViewModel(): CalendarViewModel {
        val now = FixedTimeProvider(Clock.fixed(Instant.parse("2026-01-20T00:00:00Z"), ZoneOffset.UTC))
        val repository = CalendarRepositoryImpl(room.db.photoIndexDao(), now, zones, flowOf(Unit), flowOf(emptySet()))
        return CalendarViewModel(
            object : CalendarRepository by repository {
                override fun daysFlow(month: YearMonth): Flow<Map<LocalDate, DayBucket>> =
                    repository.daysFlow(month).onStart {
                        monthsRead += month
                        if (readsHang) awaitCancellation()
                    }
            },
            index,
        )
    }

    private var viewModel by mutableStateOf<CalendarViewModel?>(null)

    private fun show(waitFor: String = "2026년 1월 20일 화요일, 사진 없음") {
        viewModel = newViewModel()
        compose.setContent {
            val places = rememberSaveableStateHolder()
            GalleryTheme {
                Box(
                    if (width ==
                        0.dp
                    ) {
                        Modifier.size(0.dp)
                    } else {
                        Modifier.width(width).padding(bottom = bottomBar)
                    },
                ) { if (shown) places.SaveableStateProvider("calendar") { CalendarScreen({ opened += it }, viewModel!!) } }
            }
        }
        waitFor(waitFor)
    }

    /** 앱이 끝났다 다시 켜진 것처럼, 남겨 둔 자리만 갖고 처음부터 다시 읽는다. [meanwhile] 은 그 사이에 일어난 일이다. */
    private fun reopen(meanwhile: () -> Unit) {
        shown = false
        compose.waitForIdle()
        meanwhile()
        viewModel = newViewModel()
        shown = true
    }

    private fun topOf(description: String) = compose.onNodeWithContentDescription(description).getBoundsInRoot().top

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
    fun `photos without a date appear below everything, even when they come later`() {
        show()
        compose.onNodeWithText("날짜 모름").assertDoesNotExist()

        add(1L to null, 2L to null)

        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            compose.onAllNodesWithText("날짜 모름").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("날짜 모름").getBoundsInRoot().top shouldBeGreaterThan topOf("2026년 1월 31일 토요일, 사진 없음")
        compose.onNodeWithText("날짜 모름").assertHasClickAction().performClick()
        compose.onNodeWithText("2장", substring = true).assertExists()
        opened shouldBe listOf(null)
    }

    @Test
    fun `only the months that are seen are read`() {
        add(1L to "1986-03-02T03:00:00Z")
        show()

        monthsRead shouldContain YearMonth.of(2026, 1)
        // 오래된 달을 놓았다가 내려온 것이 아니다.
        monthsRead shouldNotContain YearMonth.of(1986, 3)
        monthsRead.size shouldBeLessThan 6

        compose.onNode(hasScrollToIndexAction()).performScrollToKey("1986-03 1")

        waitFor("1986년 3월 2일 일요일, 사진 1장")
        monthsRead.size shouldBeLessThan 12
        monthsRead shouldNotContain YearMonth.of(2000, 1)
    }

    @Test
    fun `dragging the handle to the top goes to a photo of decades ago, and names the month it reached`() {
        add(1L to "1986-03-02T03:00:00Z")
        show()

        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        val handle = compose.onNodeWithTag("fast-scroller")
        handle.performTouchInput {
            down(center)
            moveBy(Offset(0f, -5_000f))
        }
        compose.mainClock.advanceTimeBy(100L)
        val month =
            compose
                .onNodeWithTag("fast-scroller-month")
                .fetchSemanticsNode()
                .config[SemanticsProperties.Text]
                .single()
                .text
        month shouldStartWith "1986년 "
        // 화면의 제목은 가장 위에 보이는 달이다.
        val texts = compose.onAllNodes(hasText("월", substring = true)).fetchSemanticsNodes().sortedBy { it.positionInRoot.y }
        texts
            .first()
            .config[SemanticsProperties.Text]
            .single()
            .text shouldBe month.removePrefix("1986년 ")
        handle.performTouchInput { up() }
        compose.mainClock.autoAdvance = true

        waitFor("1986년 3월 2일 일요일, 사진 1장")
        monthsRead shouldNotContain YearMonth.of(2000, 1)
    }

    @Test
    fun `the month that was seen comes back even when newer months and photos without a date appeared meanwhile`() {
        add(1L to "2020-03-02T03:00:00Z")
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("2022-05 2")
        waitFor("2022년 5월 18일 수요일, 사진 없음")
        val top = topOf("2022년 5월 18일 수요일, 사진 없음")

        reopen { add(2L to null, 3L to "2027-02-01T03:00:00Z") }

        waitFor("2022년 5월 18일 수요일, 사진 없음")
        topOf("2022년 5월 18일 수요일, 사진 없음") shouldBe top
    }

    @Test
    fun `the next year follows the last day of the year`() {
        add(1L to "2025-06-02T03:00:00Z")
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("2026-01 0")

        waitFor("2025년 12월 31일 수요일, 사진 없음")
        topOf("2026년 1월 1일 목요일, 사진 없음") shouldBeGreaterThan topOf("2025년 12월 31일 수요일, 사진 없음")
    }

    @Test
    fun `older months that the first indexing adds do not move what is seen`() {
        index.firstIndexPercent.value = 1
        show()
        val today = "2026년 1월 20일 화요일, 사진 없음"
        val atEnd = topOf(today)

        add(1L to "2025-12-02T03:00:00Z")
        waitFor("2025년 12월 2일 화요일, 사진 1장")
        topOf(today) shouldBe atEnd

        // 줄 수백 개가 한꺼번에 생긴다.
        add(2L to "2016-01-02T03:00:00Z")
        waitForMonth("2016-01")
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("2025-10 2")
        waitFor("2025년 10월 15일 수요일, 사진 없음")
        val inMiddle = topOf("2025년 10월 15일 수요일, 사진 없음")
        add(3L to "1986-03-02T03:00:00Z")
        waitForMonth("1986-03")
        topOf("2025년 10월 15일 수요일, 사진 없음") shouldBe inMiddle
    }

    @Test
    fun `the month that was seen stays when photos are added and removed`() {
        add(1L to "2020-03-02T03:00:00Z", 2L to "2027-02-01T03:00:00Z")
        show(waitFor = "2027년 2월 1일 월요일, 사진 1장")
        compose.onNode(hasScrollToIndexAction()).performScrollToKey("2022-05 2")
        val seen = "2022년 5월 18일 수요일, 사진 없음"
        waitFor(seen)
        val top = topOf(seen)

        add(3L to null, 4L to "2027-05-01T03:00:00Z", 5L to "2019-05-01T03:00:00Z")
        waitForMonth("2027-05")
        topOf(seen) shouldBe top

        runBlocking { room.db.photoIndexDao().deleteByIds(listOf(2L, 3L, 4L, 5L)) }
        waitForMonth("2027-05", exists = false)
        topOf(seen) shouldBe top
    }

    /** 달력이 그 달을 알 때까지. 화면 밖의 달은 만들지 않으므로 줄의 열쇠로 찾는다. */
    private fun waitForMonth(
        month: String,
        exists: Boolean = true,
    ) = compose.waitUntil(5_000L) {
        compose.waitForIdle()
        val indexOf =
            compose
                .onNode(hasScrollToIndexAction())
                .fetchSemanticsNode()
                .config[SemanticsProperties.IndexForKey]
        exists == indexOf("$month 0") >= 0
    }

    /** 요일 줄 아래에 보이는 첫 주의 토요일과, 그 칸의 얼마가 가려졌는지. */
    private fun firstWeek(): Pair<String, Float> {
        val header =
            compose
                .onNode(hasScrollToIndexAction())
                .fetchSemanticsNode()
                .positionInRoot.y
        val day =
            compose
                .onAllNodesWithContentDescription("토요일", substring = true)
                .fetchSemanticsNodes()
                .filter { it.positionInRoot.y + it.size.height > header + 3f }
                .minBy { it.positionInRoot.y }
        return day.config[SemanticsProperties.ContentDescription].single() to
            (header - day.positionInRoot.y).coerceAtLeast(0f) / day.size.height
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `folding and unfolding keeps the week that was seen, in the middle and at the end`() {
        add(1L to "2023-01-14T03:00:00Z")
        for (from in listOf(411.dp, 852.dp)) {
            for (toEnd in listOf(false, true)) {
                withClue("$from, $toEnd") {
                    width = from
                    if (viewModel == null) show() else compose.waitForIdle()
                    compose.onNode(hasScrollToIndexAction()).performScrollToIndex(if (toEnd) 0 else 60)
                    compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(startY = centerY + 150f, endY = centerY) }
                    compose.waitForIdle()
                    val (week, hidden) = firstWeek()

                    repeat(2) {
                        for (to in listOf(1263.dp - from, from)) {
                            shown = false
                            compose.waitForIdle()
                            width = to
                            // 창이 새로 붙으면 시스템 막대의 여백을 나중에 알고, 메뉴가 옮겨 가는 동안 자리가 없는 때가 있다.
                            bottomBar = 0.dp
                            shown = true
                            compose.waitForIdle()
                            bottomBar = 24.dp
                            compose.waitForIdle()
                            width = 0.dp
                            compose.waitForIdle()
                            width = to
                            compose.waitForIdle()
                            if (!toEnd) firstWeek().first shouldBe week
                        }
                        firstWeek().first shouldBe week
                        firstWeek().second shouldBe (hidden plusOrMinus 0.03f)
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `a week near the end comes back after folding put it at the end`() {
        add(1L to "2023-01-14T03:00:00Z")
        width = 852.dp
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(1)
        compose.waitForIdle()
        val week = firstWeek()

        for (to in listOf(411.dp, 852.dp)) {
            width = to
            compose.waitForIdle()
        }

        firstWeek() shouldBe week
    }

    @Test
    fun `the end stays the end when something appeared below it meanwhile`() {
        add(1L to "2020-03-02T03:00:00Z")
        show()

        reopen { add(2L to "2027-02-01T03:00:00Z") }

        waitFor("2027년 2월 1일 월요일, 사진 1장")
    }

    @Test
    fun `the first indexing is told until it ends`() {
        index.firstIndexPercent.value = 42
        show()
        compose.waitUntil(5_000L) { compose.onAllNodesWithText("42%", substring = true).fetchSemanticsNodes().isNotEmpty() }

        index.firstIndexPercent.value = null

        compose.waitUntil(5_000L) { compose.onAllNodesWithText("%", substring = true).fetchSemanticsNodes().isEmpty() }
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
