package com.zerokoo.gallery.feature.calendar

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class MonthWeeksTest {

    @Test fun `날짜가 요일의 칸에 놓이고 모든 날이 한 번씩 있다`() {
        DayOfWeek.entries.forEach { first ->
            generateSequence(YearMonth.of(2024, 1)) { it.plusMonths(1) }.take(36).forEach { month ->
                val weeks = MonthWeeks(month, first)
                val rows = List(weeks.count, weeks::days)

                rows.flatten().filterNotNull() shouldBe (1..month.lengthOfMonth()).map(month::atDay)
                rows.forEach { row -> row.forEachIndexed { column, date -> date?.dayOfWeek?.shouldBe(first.plus(column.toLong())) } }
                rows.none { row -> row.all { it == null } } shouldBe true
            }
        }
    }

    @Test fun `네 줄에 꼭 맞는 달도 있다`() {
        MonthWeeks(YearMonth.of(2026, 2), DayOfWeek.SUNDAY).count shouldBe 4
        MonthWeeks(YearMonth.of(2026, 2), DayOfWeek.SUNDAY).days(0).first() shouldBe LocalDate.of(2026, 2, 1)
    }
}
