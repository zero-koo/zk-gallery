package com.zerokoo.gallery.feature.calendar

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
import com.zerokoo.gallery.support.screenRule
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class CalendarScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val scrollTo: Int,
) {
    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        RuntimeEnvironment.setFontScale(fontScale)
                    }
                },
            ).around(DrawnPhotos(broken = setOf(BROKEN)))
            .around(compose)

    @Test
    fun calendar() {
        val state =
            when (name) {
                "indexing-phone-dark", "indexing-unfolded-light" -> STATE.copy(indexing = Indexing(42))

                // 오래된 달이 위에 더해져도 밀리지 않게 아래에 붙인다.
                "indexing-one-month" -> STATE.copy(months = listOf(JUNE), unknown = null, indexing = Indexing(1))

                // 15일에는 사진이 없다.
                "today-without-photos" -> STATE.copy(today = JUNE.atDay(15))

                "first-week" -> STATE.copy(today = JUNE.atDay(2), months = listOf(JUNE), unknown = null)

                "last-week" -> STATE.copy(today = JUNE.atDay(30), unknown = null)

                "large-text-long-month", "large-text-spanish" -> STATE.copy(months = STATE.months.map { it.plusMonths(4) }, unknown = null)

                else -> STATE
            }
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(calendar = { CalendarContent(state, { month -> MutableStateFlow(daysIn(month)) }, onOpenDay = {}) })
            }
        }
        val calendar = RuntimeEnvironment.getApplication().getString(R.string.calendar)
        compose.onNode(hasText(calendar) and isSelectable()).performSemanticsAction(SemanticsActions.OnClick)
        if (scrollTo > 0) compose.onNode(hasScrollToIndexAction()).performScrollToIndex(scrollTo)
        compose.waitForIdle()
        if (name.startsWith("fast-scroll")) dragHandle()
        captureScreenRoboImage("src/test/snapshots/calendar-$name.png")
    }

    private fun dragHandle() {
        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeDown(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        compose.onNodeWithTag("fast-scroller").performTouchInput {
            down(center)
            moveBy(Offset(0f, -700f))
        }
        compose.mainClock.advanceTimeBy(500L)
    }

    companion object {
        private val JUNE = YearMonth.of(2026, 6)
        private val EMPTY = YearMonth.of(2026, 5)
        private const val BROKEN = 607L
        private val STATE =
            CalendarUiState(
                today = JUNE.atDay(17),
                months = (0L..23L).map(JUNE::minusMonths),
                unknown = DayBucket(2, GridPhoto(3L, null, 0L)),
                indexing = null,
            )

        /** 사흘에 하루는 비우고, 오월은 모두 비운다. */
        private fun daysIn(month: YearMonth): Map<LocalDate, DayBucket> =
            if (month == EMPTY) {
                emptyMap()
            } else {
                (1..month.lengthOfMonth()).filter { it % 3 != 0 }.associate { day ->
                    val count =
                        when (day) {
                            4 -> 1234;
                            5 -> 1;
                            else -> day
                        }
                    month.atDay(day) to DayBucket(count, GridPhoto(month.monthValue * 100L + day, 0L, 0L))
                }
            }

        /** 아래에서 세어 일월의 셋째 주다. 그 위에 지난해의 십이월이 보인다. */
        private const val NEW_YEAR = 33

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, 0),
                arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, 0),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, 0),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", 1f, 0),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, 0),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, 0),
                arrayOf("new-year-folded-light", "$FOLDED-notnight-420dpi", 1f, NEW_YEAR),
                arrayOf("new-year-folded-dark", "$FOLDED-night-420dpi", 1f, NEW_YEAR),
                arrayOf("new-year-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, NEW_YEAR),
                arrayOf("new-year-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, NEW_YEAR),
                arrayOf("fast-scroll-phone-light", "$PHONE-notnight-420dpi", 1f, 0),
                arrayOf("fast-scroll-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, 0),
                arrayOf("indexing-phone-dark", "$PHONE-night-420dpi", 1f, 0),
                arrayOf("indexing-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, 0),
                arrayOf("indexing-one-month", "$PHONE-notnight-420dpi", 1f, 0),
                arrayOf("today-without-photos", "$PHONE-notnight-420dpi", 1f, 0),
                arrayOf("first-week", "$PHONE-night-420dpi", 1f, 0),
                arrayOf("last-week", "$PHONE-notnight-420dpi", 1f, 0),
                arrayOf("rtl-phone", "${PHONE.inRtl()}-notnight-420dpi", 1f, 1),
                arrayOf("rtl-unfolded", "${UNFOLDED.inRtl()}-night-420dpi", 1f, 1),
                arrayOf("large-text-long-month", "en-w360dp-h800dp-notnight-420dpi", 2f, 0),
                arrayOf("large-text-spanish", SPANISH, 2f, 0),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, 0),
            )
    }
}
