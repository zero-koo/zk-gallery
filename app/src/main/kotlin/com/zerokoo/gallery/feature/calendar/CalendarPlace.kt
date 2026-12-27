package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import java.time.YearMonth

/** 화면의 아래에 있는 줄과, 그 줄이 가려진 만큼. 달력의 끝이면 둘 다 0 이다. */
private val LazyListState.place get() = firstVisibleItemIndex to firstVisibleItemScrollOffset

private val End = 0 to 0

/** 맨 위에 보이는 달. 아직 놓지 않았으면 null. */
internal fun LazyListState.topMonth(rows: CalendarRows): YearMonth? =
    layoutInfo
        .run { visibleItemsInfo.lastOrNull { it.offset < viewportEndOffset - afterContentPadding } }
        ?.let { rows.months[rows.monthOf(it.index)] }

/**
 * 보던 자리. 접거나 펴서 주의 높이가 바뀌어도, 앱이 끝난 사이에 아래에 달이나 「날짜 모름」이 생겨도 맨 위에 보이던 주를 같은 높이에 둔다.
 * 달력의 끝을 보고 있었으면 새로 생긴 것이 보이게 끝에 둔다. [held] 는 마지막으로 다시 놓으며 화면 맨 위에 두려 한 주이고, 달력의 끝에 두었으면 null 이다.
 */
internal class SeenPlace(
    private var held: HeldWeek? = null,
) {
    /** 지금 놓인 크기. 되살린 뒤 아직 놓지 않았으면 null. */
    private var heights: CalendarHeights? = null

    /** [held] 를 두려고 간 곳. 여기서 넘기지 않았으면 [held] 를 다시 잡지 않는다. 다시 잡으면 접고 펼 때마다 조금씩 밀린다. */
    private var heldAt = End

    fun top(list: LazyListState): HeldWeek? {
        val heights = heights
        return when (list.place) {
            heldAt -> held
            End -> null
            else -> if (heights == null) held else heights.hold(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)
        }
    }

    /** 달력을 놓기 바로 전에 부른다. */
    fun keep(
        list: LazyListState,
        new: CalendarHeights,
    ) {
        val old = heights
        if (new === old) return
        val top = if (old == null) held else top(list)
        heights = new
        // 창이 새로 붙으면 시스템 막대의 여백을 나중에 안다. 다시 놓은 뒤로 넘겼으면 LazyColumn 이 아래에 보이던 주를 지킨다.
        if (old?.hasSameRows(new) == true && list.place != heldAt) return
        val place = top?.let(new::itemFor) ?: End
        held = top
        heldAt = place
        // 넘기는 중에 부르면 멈추므로, 위에 오래된 달만 더해져 옮길 것이 없으면 부르지 않는다.
        if (top == null || place != list.place) list.requestScrollToItem(place.first, place.second)
    }

    companion object {
        fun saver(list: LazyListState) =
            listSaver<SeenPlace, Any>(
                save = { seen -> seen.top(list)?.run { listOf("$month", weeks, y) }.orEmpty() },
                // 앱을 올리기 전에 남긴 것에는 주가 정수로 있다.
                restore = { (month, weeks, y) ->
                    SeenPlace(HeldWeek(YearMonth.parse(month as String), (weeks as Number).toFloat(), y as Int))
                },
            )
    }
}

/** 너비가 없는 동안에도 잊지 않게 달력을 놓는 곳의 밖에 둔다. */
@Composable
internal fun rememberSeenPlace(list: LazyListState): SeenPlace = rememberSaveable(saver = SeenPlace.saver(list)) { SeenPlace() }
