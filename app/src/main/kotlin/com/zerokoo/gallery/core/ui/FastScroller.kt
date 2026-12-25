package com.zerokoo.gallery.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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

/** 이만큼의 화면을 넘는 목록에서만 손잡이가 쓸모 있다. */
private const val MIN_SCREENS = 4

/** 넘기는 목록의 높이와 자리를 서로 바꾸는 표. 높이는 모두 픽셀이다. */
interface ScrollHeights {
    /** 한 번에 보이는 높이. */
    val viewport: Int

    /** 끝까지 넘긴 높이. */
    val scrollable: Int

    /** 그 높이에 있는 줄의 첫 자리와, 그 줄에서 더 넘긴 높이. */
    fun itemAt(height: Int): Pair<Int, Int>
}

/**
 * 넘기는 동안 오른쪽에 나오는 손잡이. 끌면 목록이 그 비율의 자리로 간다. [month] 가 있으면 화면 맨 위에 놓인 달을 옆에 보여 준다.
 * [firstHeight] 는 지금 넘긴 높이다. [onScrollTo] 는 갈 자리와 거기서 더 넘길 높이를 받는다.
 */
@Composable
fun BoxScope.FastScroller(
    heights: ScrollHeights,
    list: ScrollableState,
    firstHeight: () -> Int,
    onScrollTo: (item: Int, offset: Int) -> Unit,
    modifier: Modifier = Modifier,
    month: (@Composable () -> String)?,
) {
    val handlePx = with(LocalDensity.current) { HandleSize.toPx() }
    val viewport = heights.viewport
    val track = viewport - handlePx
    // 아주 낮은 창에서는 메뉴 위에 손잡이가 들어갈 자리도 없다.
    if (track <= 0) return

    /** 끄는 손잡이의 높이. 끌지 않으면 null. */
    var dragged by remember { mutableStateOf<Float?>(null) }

    fun handleTop(): Float = dragged ?: firstHeight().toFloat().div(heights.scrollable.coerceAtLeast(1)).coerceIn(0f, 1f) * track

    var shown by remember { mutableStateOf(false) }
    val moving = dragged != null || list.isScrollInProgress
    LaunchedEffect(moving) {
        if (!moving) delay(1_500L)
        shown = moving
    }

    AnimatedVisibility(
        visible = shown && heights.scrollable + viewport > viewport * MIN_SCREENS,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier.align(Alignment.TopEnd).offset { IntOffset(0, handleTop().roundToInt()) },
    ) {
        // 끄는 동안 목록이 줄어 손잡이가 사라지면 손을 뗀 것을 알 수 없다.
        DisposableEffect(Unit) { onDispose { dragged = null } }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            if (dragged != null && month != null) {
                Text(
                    text = month(),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier =
                        Modifier
                            .testTag("fast-scroller-month")
                            .semantics { hideFromAccessibility() }
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, MaterialTheme.shapes.large)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                )
            }
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier =
                    Modifier
                        .testTag("fast-scroller")
                        // 낭독기는 목록을 스스로 넘긴다. 나타났다 사라지는 손잡이에는 멈추지 않는다.
                        .semantics { hideFromAccessibility() }
                        .size(HandleSize)
                        .systemGestureExclusion()
                        .draggable(
                            orientation = Orientation.Vertical,
                            startDragImmediately = true,
                            state =
                                rememberDraggableState { delta ->
                                    val top = ((dragged ?: handleTop()) + delta).coerceIn(0f, track)
                                    dragged = top
                                    val (item, offset) = heights.itemAt((top / track * heights.scrollable).roundToInt())
                                    onScrollTo(item, offset)
                                },
                            onDragStarted = { dragged = handleTop() },
                            onDragStopped = { dragged = null },
                        ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier =
                        Modifier
                            .size(width = 32.dp, height = HandleSize)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh, HandleShape),
                ) {
                    Icon(painterResource(R.drawable.ic_fast_scroll), null, tint = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
