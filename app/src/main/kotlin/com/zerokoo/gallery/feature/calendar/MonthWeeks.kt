package com.zerokoo.gallery.feature.calendar

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

private const val DAYS_IN_WEEK = 7

/** 한 달의 날짜를 주마다 한 줄로 놓는다. */
class MonthWeeks(
    private val month: YearMonth,
    firstDayOfWeek: DayOfWeek,
) {
    /** 첫 줄에서 1일 앞의 빈칸. */
    private val blanks = (month.atDay(1).dayOfWeek.value - firstDayOfWeek.value).mod(DAYS_IN_WEEK)

    val count: Int = (blanks + month.lengthOfMonth() + DAYS_IN_WEEK - 1) / DAYS_IN_WEEK

    /** 이 달의 날이 아닌 칸은 null. */
    fun days(week: Int): List<LocalDate?> =
        List(DAYS_IN_WEEK) { column ->
            (week * DAYS_IN_WEEK + column - blanks + 1).takeIf { it in 1..month.lengthOfMonth() }?.let(month::atDay)
        }
}
