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

    private fun heights(
        rows: CalendarRows,
        week: Int = 110,
    ) = CalendarHeights(rows, CalendarMeasure(viewport = 1000, unknown = 150, header = 70, week = week))

    @Test fun `높이와 줄을 서로 바꿔도 같은 자리다`() {
        listOf(true, false).forEach { hasUnknown ->
            val rows = rows(hasUnknown)
            val heights = heights(rows)
            // 줄을 아래에서 하나씩 쌓아 만든 정답과 견준다.
            var bottom = 0
            var row = 0

            fun check(size: Int) {
                withClue("$hasUnknown, $row") {
                    val scrolled = heights.scrollable - bottom
                    heights.heightOf(row, 0) shouldBe scrolled
                    heights.itemAt(scrolled) shouldBe (row to 0)
                    heights.itemAt(scrolled - size + 1) shouldBe (row to size - 1)
                }
                bottom += size
                row++
            }
            if (hasUnknown) check(150)
            rows.weeks.forEachIndexed { index, weeks ->
                rows.startOf(index) shouldBe row
                repeat(weeks.count) { check(110) }
                // 맨 위의 달은 머리글이 없다.
                if (index < rows.months.lastIndex) check(70)
                rows.monthOf(row - 1) shouldBe index
            }
            heights.scrollable shouldBe bottom - 1000
        }
    }

    @Test fun `날짜 모름의 줄은 가장 최근 달에 딸린다`() {
        rows(hasUnknown = true).monthOf(0) shouldBe 0
        rows(hasUnknown = false).monthOf(0) shouldBe 0
    }

    @Test fun `맨 위에 보이던 주는 주의 높이가 바뀌거나 달이 더해져도 같은 높이에 있다`() {
        val before = heights(rows(hasUnknown = false))
        val wide = heights(rows(hasUnknown = false), week = 263)
        val more = heights(rows(hasUnknown = true, listOf(YearMonth.of(2030, 1), june.plusMonths(1)) + rows(false).months))
        for (row in 20..60) {
            for (offset in listOf(0, 1, 69)) {
                val held = before.hold(row, offset)
                withClue("$row $offset $held") {
                    before.itemFor(held) shouldBe (row to offset)
                    more.itemFor(held).let { (item, inItem) -> more.hold(item, inItem) } shouldBe held
                    wide.itemFor(held).let { (item, inItem) -> wide.hold(item, inItem) }.run {
                        month shouldBe held.month
                        weeks.toInt() shouldBe held.weeks.toInt()
                        y shouldBe held.y
                    }
                }
            }
        }
    }

    @Test fun `오래된 달이 더해져도 보던 줄의 번호가 그대로다`() {
        val few = heights(rows(hasUnknown = true, (0L..12L).map(june::minusMonths)))
        val many = heights(rows(hasUnknown = true))

        many.itemFor(few.hold(20, 30)) shouldBe (20 to 30)
    }

    @Test fun `남겨 둔 달이 없어졌으면 그보다 앞선 가까운 달로 간다`() {
        val heights = heights(rows(hasUnknown = false, listOf(YearMonth.of(2030, 1)) + (0L..30L).map(june::minusMonths)))
        val itemFor = { month: YearMonth -> heights.itemFor(HeldWeek(month, 1f, 0)) }

        itemFor(YearMonth.of(2028, 1)) shouldBe itemFor(june)
        // 가장 오래된 달의 둘째 주가 맨 위다.
        itemFor(YearMonth.of(1986, 3)) shouldBe itemFor(june.minusMonths(30))
        // 끝보다 더 넘길 수는 없다.
        itemFor(YearMonth.of(2031, 1)) shouldBe (0 to 0)
    }
}
