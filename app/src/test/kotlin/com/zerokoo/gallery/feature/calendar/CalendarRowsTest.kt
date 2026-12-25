package com.zerokoo.gallery.feature.calendar

import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.DayOfWeek
import java.time.YearMonth

class CalendarRowsTest {
    private val june = YearMonth.of(2026, 6)

    private fun rows(
        hasUnknown: Boolean,
        months: List<YearMonth> = (0L..500L).map(june::minusMonths),
    ) = CalendarRows(months, hasUnknown, DayOfWeek.SUNDAY)

    @Test fun `높이와 줄을 서로 바꿔도 같은 자리다`() {
        listOf(true, false).forEach { hasUnknown ->
            val rows = rows(hasUnknown)
            val heights = CalendarHeights(rows, CalendarMeasure(viewport = 1000, unknown = 150, header = 70, week = 110))
            // 줄을 하나씩 쌓아 만든 정답과 견준다.
            var top = 0
            var row = 0

            fun check(size: Int) {
                withClue("$hasUnknown, $row") {
                    heights.heightOf(row, 0) shouldBe top
                    heights.itemAt(top) shouldBe (row to 0)
                    heights.itemAt(top + size - 1) shouldBe (row to size - 1)
                }
                top += size
                row++
            }
            if (hasUnknown) check(150)
            rows.weeks.forEachIndexed { index, weeks ->
                rows.startOf(index) shouldBe row
                // 맨 위의 달은 머리글이 없다.
                if (index > 0 || hasUnknown) check(70)
                rows.firstWeekOf(index) shouldBe row
                repeat(weeks.count) { check(110) }
                rows.monthOf(row - 1) shouldBe index
            }
            heights.scrollable shouldBe top - 1000
        }
    }

    @Test fun `날짜 모름의 줄은 어느 달도 아니다`() {
        rows(hasUnknown = true).monthOf(0) shouldBe null
        rows(hasUnknown = false).monthOf(0) shouldBe 0
    }

    @Test fun `남겨 둔 달은 위에 무엇이 생겨도 그 달의 같은 주다`() {
        val march = YearMonth.of(2026, 3)
        val before = rows(hasUnknown = false)
        val after = rows(hasUnknown = true, listOf(YearMonth.of(2030, 1), june.plusMonths(1)) + before.months)

        before.rowOf(march, 2) shouldBe before.firstWeekOf(3) + 2
        after.rowOf(march, 2) shouldBe after.firstWeekOf(5) + 2
    }

    @Test fun `남겨 둔 달이 없어졌으면 가까운 달로 간다`() {
        val rows = rows(hasUnknown = false, listOf(YearMonth.of(2030, 1), june, june.minusMonths(1)))

        rows.rowOf(YearMonth.of(2028, 1), 3) shouldBe rows.startOf(1)
        rows.rowOf(YearMonth.of(1986, 3), 3) shouldBe rows.startOf(2)
        rows.rowOf(YearMonth.of(2031, 1), 3) shouldBe 0
    }
}
