package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.zerokoo.gallery.core.ui.DateShape
import com.zerokoo.gallery.core.ui.FastScroller
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.rememberDateNames
import java.time.YearMonth

/** [showsMonth] 면 끄는 동안 달을 보여 준다. */
@Composable
internal fun BoxScope.GridFastScroller(
    items: GridItems,
    columns: Int,
    measure: GridMeasure,
    state: LazyGridState,
    backdrop: Backdrop,
    showsMonth: Boolean,
) {
    val heights = remember(items, columns, measure) { GridHeights(items, columns, measure) }
    val month by remember(items) { derivedStateOf { items.monthAt(state) } }
    val monthNames = rememberDateNames(DateShape.Month)
    FastScroller(
        heights = heights,
        list = state,
        backdrop = backdrop,
        firstHeight = { heights.heightOf(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) },
        onScrollTo = state::requestScrollToItem,
        month =
            if (showsMonth) {
                { month.name(monthNames) }
            } else {
                null
            },
    )
}

/** 제목 바로 아래에 놓인 사진의 달. 틈이 놓였으면 그 아래의 사진이다. 「날짜 모름」이면 null. */
internal fun GridItems.monthAt(state: LazyGridState): YearMonth? {
    val first = state.firstVisibleItemIndex
    return dateOf(if (isGap(first)) first + 1 else first)?.let(YearMonth::from)
}
