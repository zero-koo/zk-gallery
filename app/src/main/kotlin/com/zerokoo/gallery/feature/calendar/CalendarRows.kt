package com.zerokoo.gallery.feature.calendar

import com.zerokoo.gallery.core.ui.ScrollHeights
import java.time.DayOfWeek
import java.time.YearMonth
import kotlin.math.roundToInt

/**
 * 달력의 줄. 오래된 달이 위에 있지만 번호는 맨 아래부터 센다. 「날짜 모름」이 있으면 첫 줄이고, 그 위로 달마다 주와 머리글이 쌓인다.
 * 색인이 오래된 달을 더하는 동안에도 보던 줄의 번호가 그대로라 자리가 튀지 않는다. [months] 는 최근 것부터다.
 */
class CalendarRows(
    val months: List<YearMonth>,
    val hasUnknown: Boolean,
    firstDayOfWeek: DayOfWeek,
) {
    val weeks: List<MonthWeeks> = months.map { MonthWeeks(it, firstDayOfWeek) }

    /** 달마다 가장 아래의 줄. 마지막은 줄의 수다. */
    private val starts =
        weeks.indices.runningFold(if (hasUnknown) 1 else 0) { row, month -> row + weeks[month].count + if (hasHeader(month)) 1 else 0 }

    /** 맨 위에 놓이는 달의 이름은 화면의 제목이 대신하므로 머리글이 없다. */
    fun hasHeader(month: Int): Boolean = month < months.lastIndex

    fun startOf(month: Int): Int = starts[month]

    /** 「날짜 모름」은 가장 최근 달에 딸린 것으로 본다. */
    fun monthOf(row: Int): Int =
        starts
            .binarySearch(row)
            .let { if (it >= 0) it else -it - 2 }
            .coerceIn(months.indices)
}

/** 놓인 달력의 크기. 모두 픽셀이다. */
data class CalendarMeasure(
    val viewport: Int,
    val unknown: Int,
    val header: Int,
    val week: Int,
)

/** 다시 놓아도 같은 높이에 있어야 하는 곳. [month] 의 첫 주에서 [weeks] 주만큼 내려온 곳이 화면의 [y] 에 있었다. */
internal data class HeldWeek(
    val month: YearMonth,
    val weeks: Float,
    val y: Int,
)

/** 달력 전체의 높이와, 높이와 줄을 서로 바꾸는 표. 머리글과 주의 높이가 모두 같아서 놓아 보지 않아도 셀 수 있다. */
class CalendarHeights(
    private val rows: CalendarRows,
    private val measure: CalendarMeasure,
) : ScrollHeights {
    override val viewport: Int get() = measure.viewport

    /** 달마다 달력의 끝에서 그 달의 아래까지. 마지막은 달력의 높이다. */
    private val bottoms =
        rows.weeks.indices.runningFold(if (rows.hasUnknown) measure.unknown else 0) { bottom, month ->
            bottom + rows.weeks[month].count * measure.week + headerOf(month)
        }

    override val scrollable: Int = (bottoms.last() - measure.viewport).coerceAtLeast(0)

    private fun headerOf(month: Int) = if (rows.hasHeader(month)) measure.header else 0

    /** 화면의 높이만 다른지. */
    internal fun hasSameRows(other: CalendarHeights) = rows === other.rows && measure.copy(viewport = 0) == other.measure.copy(viewport = 0)

    /** 화면의 아래에 [item] 이 [offset] 만큼 가려져 있을 때, 달력의 처음에서 넘긴 높이. */
    fun heightOf(
        item: Int,
        offset: Int,
    ): Int = scrollable - fromEnd(item, offset)

    private fun fromEnd(
        item: Int,
        offset: Int,
    ): Int {
        val month = rows.monthOf(item)
        val above = item - rows.startOf(month)
        return offset + if (above < 0) 0 else bottoms[month] + above * measure.week
    }

    override fun itemAt(height: Int): Pair<Int, Int> = itemFromEnd(scrollable - height)

    private fun itemFromEnd(height: Int): Pair<Int, Int> {
        val month = bottoms.binarySearch(height).let { if (it >= 0) it else -it - 2 }.coerceAtMost(rows.months.lastIndex)
        if (month < 0) return 0 to height
        val inMonth = height - bottoms[month]
        val above = (inMonth / measure.week).coerceAtMost(rows.weeks[month].count)
        return rows.startOf(month) + above to inMonth - above * measure.week
    }

    /** 화면의 아래에 [item] 이 [offset] 만큼 가려져 있을 때 맨 위에 보이는 주. */
    internal fun hold(
        item: Int,
        offset: Int,
    ): HeldWeek {
        val top = (fromEnd(item, offset) + viewport).coerceAtMost(bottoms.last())
        val month = bottoms.binarySearch(top).let { if (it >= 0) it - 1 else -it - 2 }.coerceIn(rows.months.indices)
        val below = bottoms[month + 1] - headerOf(month) - top
        return HeldWeek(rows.months[month], below.coerceAtLeast(0).toFloat() / measure.week, (-below).coerceAtLeast(0))
    }

    /** [held] 가 제 높이에 오는 줄과, 그 줄이 화면의 아래에 가려지는 만큼. 그 달이 없어졌으면 그보다 앞선 가장 가까운 달에 둔다. */
    internal fun itemFor(held: HeldWeek): Pair<Int, Int> {
        val month = rows.months.indexOfFirst { it <= held.month }.let { if (it < 0) rows.months.lastIndex else it }
        val top = bottoms[month + 1] - headerOf(month) - (held.weeks * measure.week).roundToInt() + held.y
        return itemFromEnd((top - viewport).coerceIn(0, scrollable))
    }
}
