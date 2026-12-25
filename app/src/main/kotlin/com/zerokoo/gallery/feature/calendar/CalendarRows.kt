package com.zerokoo.gallery.feature.calendar

import com.zerokoo.gallery.core.ui.ScrollHeights
import java.time.DayOfWeek
import java.time.YearMonth

/** 달력의 줄. 「날짜 모름」이 있으면 첫 줄이고, 그 뒤로 달마다 머리글 한 줄과 주가 이어진다. [months] 는 최근 것부터다. */
class CalendarRows(
    val months: List<YearMonth>,
    val hasUnknown: Boolean,
    firstDayOfWeek: DayOfWeek,
) {
    val weeks: List<MonthWeeks> = months.map { MonthWeeks(it, firstDayOfWeek) }

    /** 달마다 첫 줄. 마지막은 달력의 끝이다. */
    private val starts = weeks.indices.runningFold(if (hasUnknown) 1 else 0) { row, month -> row + headers(month) + weeks[month].count }

    /** 맨 위에 놓이는 달의 이름은 화면의 제목이 대신하므로 머리글이 없다. */
    fun hasHeader(month: Int): Boolean = month > 0 || hasUnknown

    private fun headers(month: Int) = if (hasHeader(month)) 1 else 0

    fun startOf(month: Int): Int = starts[month]

    fun firstWeekOf(month: Int): Int = starts[month] + headers(month)

    /** 「날짜 모름」의 줄이면 null. */
    fun monthOf(row: Int): Int? =
        starts
            .binarySearch(row)
            .let { if (it >= 0) it else -it - 2 }
            .coerceAtMost(months.lastIndex)
            .takeIf { it >= 0 }

    /** 그 달의 [week] 번째 주. 그 달이 없어졌으면 그보다 앞선 가장 가까운 달로, 그것도 없으면 마지막 달로 간다. */
    fun rowOf(
        month: YearMonth,
        week: Int,
    ): Int {
        val at = months.indexOfFirst { it <= month }
        return when {
            at < 0 -> startOf(months.lastIndex)
            months[at] == month -> firstWeekOf(at) + week.coerceAtMost(weeks[at].count - 1)
            else -> startOf(at)
        }
    }
}

/** 놓인 달력의 크기. 모두 픽셀이다. */
data class CalendarMeasure(
    val viewport: Int,
    val unknown: Int,
    val header: Int,
    val week: Int,
)

/** 달력 전체의 높이와, 높이와 줄을 서로 바꾸는 표. 머리글과 주의 높이가 모두 같아서 놓아 보지 않아도 셀 수 있다. */
class CalendarHeights(
    private val rows: CalendarRows,
    private val measure: CalendarMeasure,
) : ScrollHeights {
    override val viewport: Int get() = measure.viewport

    /** 달마다 위쪽 끝. 마지막은 달력의 끝이다. */
    private val tops =
        rows.weeks.indices.runningFold(if (rows.hasUnknown) measure.unknown else 0) { top, month ->
            top + headerOf(month) + rows.weeks[month].count * measure.week
        }

    override val scrollable: Int = (tops.last() - measure.viewport).coerceAtLeast(0)

    private fun headerOf(month: Int) = if (rows.hasHeader(month)) measure.header else 0

    fun heightOf(
        item: Int,
        offset: Int,
    ): Int {
        val month = rows.monthOf(item) ?: return offset
        val week = item - rows.firstWeekOf(month)
        return tops[month] + offset + if (week < 0) 0 else headerOf(month) + week * measure.week
    }

    override fun itemAt(height: Int): Pair<Int, Int> {
        val month = tops.binarySearch(height).let { if (it >= 0) it else -it - 2 }
        if (month < 0) return 0 to height
        val inMonth = height - tops[month]
        val inWeeks = inMonth - headerOf(month)
        return if (inWeeks <
            0
        ) {
            rows.startOf(month) to inMonth
        } else {
            rows.firstWeekOf(month) + inWeeks / measure.week to inWeeks % measure.week
        }
    }
}
