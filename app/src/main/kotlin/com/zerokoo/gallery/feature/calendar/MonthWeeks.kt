package com.zerokoo.gallery.feature.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** 한 달의 날짜를 주마다 한 줄로 놓는다. */
class MonthWeeks(
    private val month: YearMonth,
    firstDayOfWeek: DayOfWeek,
) {
    /** 첫 줄에서 1일 앞의 빈칸. */
    private val blanks = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value).mod(7)

    val count: Int = (blanks + month.lengthOfMonth() + 6) / 7

    /** 이 달의 날이 아닌 칸은 null. */
    fun days(week: Int): List<LocalDate?> =
        List(7) { column ->
            (week * 7 + column - blanks + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
        }
}
