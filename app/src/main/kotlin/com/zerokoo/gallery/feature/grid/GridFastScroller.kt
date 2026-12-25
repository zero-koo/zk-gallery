package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import com.zerokoo.gallery.core.ui.FastScroller

/** 머리글이 있는 격자면 끄는 동안 달을 보여 준다. */
@Composable
fun BoxScope.GridFastScroller(
    items: GridItems,
    columns: Int,
    state: LazyGridState,
    monthName: @Composable (month: Int) -> String,
) {
    val gap = with(LocalDensity.current) { PhotoGap.roundToPx() }
    val measure by remember(gap, items.hasHeaders) { derivedStateOf { state.measured(gap, items.hasHeaders) } }
    val heights = measure?.let { remember(items, columns, it) { GridHeights(items, columns, it) } } ?: return
    val month by remember(items) { derivedStateOf { items.monthOf(state.firstVisibleItemIndex) } }
    FastScroller(
        heights = heights,
        list = state,
        firstHeight = { heights.heightOf(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset) },
        onScrollTo = state::requestScrollToItem,
        month =
            if (items.hasHeaders) {
                { monthName(month) }
            } else {
                null
            },
    )
}

/** 머리글이 있는 격자는 놓인 머리글이 하나라도 있어야 크기를 안다. 사진을 보는 동안에는 늘 하나가 위에 붙어 있다. */
private fun LazyGridState.measured(
    gap: Int,
    hasHeaders: Boolean,
): GridMeasure? {
    val header =
        layoutInfo.visibleItemsInfo
            .firstOrNull { it.contentType == ItemType.Header }
            ?.size
            ?.height
    if (hasHeaders && header == null) return null
    return GridMeasure(
        viewport = layoutInfo.viewportSize.height - layoutInfo.afterContentPadding,
        width = layoutInfo.viewportSize.width,
        header = header ?: 0,
        gap = gap,
    )
}
