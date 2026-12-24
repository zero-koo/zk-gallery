package com.zerokoo.gallery.feature.grid

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val HandleSize = 48.dp

/** 화면 끝에 붙은 쪽은 각지고 반대쪽은 둥근 끝이다. */
private val HandleShape = RoundedCornerShape(topStartPercent = 50, bottomStartPercent = 50)

/** 이만큼의 화면을 넘는 격자에서만 손잡이가 쓸모 있다. */
private const val MIN_SCREENS = 4

/** 넘기는 동안 오른쪽에 나오는 손잡이. 끌면 격자가 그 비율의 자리로 가고, 머리글이 있는 격자면 화면 맨 위에 놓인 달을 옆에 보여 준다. */
@Composable
fun BoxScope.FastScroller(items: GridItems, columns: Int, state: LazyGridState, monthName: @Composable (month: Int) -> String) {
    val gap = with(LocalDensity.current) { PhotoGap.roundToPx() }
    val handlePx = with(LocalDensity.current) { HandleSize.toPx() }
    val measure by remember(gap, items.hasHeaders) { derivedStateOf { state.measured(gap, items.hasHeaders) } }
    val heights = measure?.let { remember(items, columns, it) { GridHeights(items, columns, it) } } ?: return
    val viewport = measure?.viewport ?: return
    val track = viewport - handlePx

    /** 끄는 손잡이의 높이. 끌지 않으면 null. */
    var dragged by remember { mutableStateOf<Float?>(null) }
    fun handleTop(): Float =
        dragged ?: heights.heightOf(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset).toFloat()
            .div(heights.scrollable.coerceAtLeast(1)).coerceIn(0f, 1f) * track

    var shown by remember { mutableStateOf(false) }
    val moving = dragged != null || state.isScrollInProgress
    LaunchedEffect(moving) {
        if (!moving) delay(1_500L)
        shown = moving
    }

    AnimatedVisibility(
        visible = shown && heights.scrollable + viewport > viewport * MIN_SCREENS,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = Modifier.align(Alignment.TopEnd).offset { IntOffset(0, handleTop().roundToInt()) },
    ) {
        // 끄는 동안 격자가 줄어 손잡이가 사라지면 손을 뗀 것을 알 수 없다.
        DisposableEffect(Unit) { onDispose { dragged = null } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (dragged != null && items.hasHeaders) {
                val month by remember(items) { derivedStateOf { items.monthOf(state.firstVisibleItemIndex) } }
                Text(
                    text = monthName(month),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .testTag("fast-scroller-month")
                        .semantics { hideFromAccessibility() }
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .testTag("fast-scroller")
                    // 낭독기는 격자를 스스로 넘긴다. 나타났다 사라지는 손잡이에는 멈추지 않는다.
                    .semantics { hideFromAccessibility() }
                    .size(HandleSize)
                    .systemGestureExclusion()
                    .draggable(
                        orientation = Orientation.Vertical,
                        startDragImmediately = true,
                        state = rememberDraggableState { delta ->
                            val top = ((dragged ?: handleTop()) + delta).coerceIn(0f, track)
                            dragged = top
                            val (item, offset) = heights.itemAt((top / track * heights.scrollable).roundToInt())
                            state.requestScrollToItem(item, offset)
                        },
                        onDragStarted = { dragged = handleTop() },
                        onDragStopped = { dragged = null },
                    ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = 32.dp, height = HandleSize)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, HandleShape),
                ) {
                    Icon(painterResource(R.drawable.ic_fast_scroll), null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

/** 머리글이 있는 격자는 놓인 머리글이 하나라도 있어야 크기를 안다. 사진을 보는 동안에는 늘 하나가 위에 붙어 있다. */
private fun LazyGridState.measured(gap: Int, hasHeaders: Boolean): GridMeasure? {
    val header = layoutInfo.visibleItemsInfo.firstOrNull { it.contentType == ItemType.Header }?.size?.height
    if (hasHeaders && header == null) return null
    return GridMeasure(
        viewport = layoutInfo.viewportSize.height - layoutInfo.afterContentPadding,
        width = layoutInfo.viewportSize.width,
        header = header ?: 0,
        gap = gap,
    )
}
