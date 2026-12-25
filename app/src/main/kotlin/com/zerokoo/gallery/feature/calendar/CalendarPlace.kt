package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth
import kotlin.math.abs
import kotlin.math.roundToInt

/** 달력의 위에서 [y] 만큼 내려온 곳에 보이는 주. [week] 는 그 달의 몇 번째 주인지이고 0부터다. [part] 는 그 주에서 [y] 보다 위에 있는 만큼이고, 주의 높이가 1이다. */
private data class HeldWeek(
    val month: YearMonth,
    val week: Int,
    val y: Int,
    val part: Float,
)

/** 화면에 놓인 것. [placed] 는 주의 높이가 바뀌었을 때 화면 맨 위에 두려 한 주이다. */
private class Shown(
    var placed: HeldWeek? = null,
) {
    var weekHeight = 0
    var bottom = 0

    /** 지금 맨 위에 보이는 주. 맨 위를 보고 있으면 null 이다. [placed] 를 둔 뒤로 넘기지 않았으면 그대로 준다. */
    fun top(
        list: LazyListState,
        rows: CalendarRows,
    ): HeldWeek? {
        val layout = list.layoutInfo
        // 메뉴가 옮겨 가는 동안 너비가 없을 때가 있다. 그때 보이는 것은 보던 것이 아니다.
        val unseen = layout.visibleItemsInfo.isEmpty() || layout.viewportSize.width == 0
        return if (unseen || placed?.isStill(list, rows) == true) {
            placed
        } else if (list.atTop) {
            null
        } else {
            topSeen(list, rows)
        }
    }
}

/** 두려 한 곳에 있는지. 아래에 남은 주가 모자라면 달력이 그보다 아래에 둔다. */
private fun HeldWeek.isStill(
    list: LazyListState,
    rows: CalendarRows,
): Boolean {
    val row = rows.rowOf(month, week)
    val item = list.layoutInfo.visibleItemsInfo.find { it.index == row } ?: return false
    val below = item.offset + part * item.size - y
    return abs(below) <= 1f || (below > 0 && !list.canScrollForward)
}

/** 위로 다 지나가지 않은 첫 주. */
private fun topSeen(
    list: LazyListState,
    rows: CalendarRows,
): HeldWeek? {
    val week = list.layoutInfo.visibleItemsInfo.firstOrNull { it.contentType == RowType.Week && it.offset + it.size > 0 } ?: return null
    val month = rows.monthOf(week.index) ?: return null
    val y = week.offset.coerceAtLeast(0)
    return HeldWeek(rows.months[month], week.index - rows.firstWeekOf(month), y, (y - week.offset).toFloat() / week.size)
}

internal val LazyListState.atTop get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

/**
 * 접거나 펴서 주의 높이가 바뀌어도, 앱이 끝난 사이에 위에 달이나 「날짜 모름」이 생겨도 맨 위에 보이던 주를 같은 높이에 둔다.
 * 맨 위를 보고 있었으면 새로 생긴 것이 보이게 맨 위에 둔다.
 */
@Composable
internal fun KeepPlace(
    list: LazyListState,
    rows: CalendarRows,
    weekHeight: Int,
    bottom: Int,
) {
    val shown =
        rememberSaveable(
            saver =
                listSaver<Shown, Any>(
                    save = { shown -> shown.top(list, rows)?.run { listOf("$month", week, y, part) } ?: emptyList() },
                    restore = { (month, week, y, part) ->
                        Shown(HeldWeek(YearMonth.parse(month as String), week as Int, y as Int, part as Float))
                    },
                ),
        ) { Shown() }
    SideEffect {
        val resized = shown.weekHeight != weekHeight
        // 창이 새로 붙으면 시스템 막대의 여백을 나중에 안다. 달력의 끝에서는 그때 다시 놓아야 끝에 닿는다.
        val replace = resized || (shown.bottom != bottom && shown.placed?.isStill(list, rows) == true)
        shown.weekHeight = weekHeight
        shown.bottom = bottom
        val held = if (replace) shown.top(list, rows).also { shown.placed = it } else null
        when {
            held != null -> {
                if (weekHeight >
                    0
                ) {
                    list.requestScrollToItem(rows.rowOf(held.month, held.week), (held.part * weekHeight - held.y).roundToInt())
                }
            }

            // LazyColumn 은 위에 새로 생긴 것을 두고 보던 달에 남는다.
            list.atTop -> {
                list.requestScrollToItem(0)
            }
        }
    }
}
