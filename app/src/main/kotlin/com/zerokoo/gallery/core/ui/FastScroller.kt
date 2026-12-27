package com.zerokoo.gallery.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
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
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val HandleWidth = 38.dp
private val HandleHeight = 58.dp

/** 손잡이와 화면 끝 사이. 누르는 자리는 화면 끝까지다. */
private val EndMargin = 6.dp

private val HandleTouch = 48.dp

/** 손잡이와 달 사이가 10dp 가 되게 한다. */
private val LabelGap = 10.dp - (HandleTouch - HandleWidth - EndMargin)

/** 달을 적은 표의 높이. 기기의 글자가 크면 더 높다. */
private val LabelHeight = 44.dp

/** 이만큼의 화면을 넘는 목록에서만 손잡이가 쓸모 있다. */
private const val MIN_SCREENS = 4

/** 넘기는 목록의 높이와 자리를 서로 바꾸는 표. 높이는 모두 픽셀이다. */
interface ScrollHeights {
    /** 한 번에 보이는 높이. */
    val viewport: Int

    /** 끝까지 넘긴 높이. */
    val scrollable: Int

    /** 그 높이로 넘길 때 목록에 줄 줄의 첫 자리와, 그 줄에서 더 넘긴 높이. 아래에서부터 놓는 목록이면 화면의 아래에 오는 줄이다. */
    fun itemAt(height: Int): Pair<Int, Int>
}

/**
 * 넘기는 동안 오른쪽에 나오는 유리 손잡이. [backdrop] 은 넘기는 목록을 담은 것이다. 끌면 목록이 그 비율의 자리로 간다. [month] 가 있으면 화면 맨 위에 놓인 달을 옆에 보여 준다.
 * [firstHeight] 는 지금 넘긴 높이다. [onScrollTo] 는 갈 자리와 거기서 더 넘길 높이를 받는다.
 */
@Composable
fun BoxScope.FastScroller(
    heights: ScrollHeights,
    list: ScrollableState,
    backdrop: Backdrop,
    firstHeight: () -> Int,
    onScrollTo: (item: Int, offset: Int) -> Unit,
    modifier: Modifier = Modifier,
    month: (@Composable () -> String)?,
) {
    val handlePx = with(LocalDensity.current) { HandleHeight.toPx() }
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(LabelGap)) {
            if (dragged != null && month != null) {
                Glass(
                    backdrop,
                    LabelHeight / 2,
                    Modifier.testTag("fast-scroller-month").semantics(mergeDescendants = true) { hideFromAccessibility() },
                ) {
                    Text(
                        text = month(),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.heightIn(min = LabelHeight).wrapContentHeight().padding(horizontal = 18.dp),
                    )
                }
            }
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier =
                    Modifier
                        .testTag("fast-scroller")
                        // 낭독기는 목록을 스스로 넘긴다. 나타났다 사라지는 손잡이에는 멈추지 않는다.
                        .semantics { hideFromAccessibility() }
                        .size(width = HandleTouch, height = HandleHeight)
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
                Glass(backdrop, HandleWidth / 2, Modifier.padding(end = EndMargin).size(HandleWidth, HandleHeight)) {
                    Icon(painterResource(R.drawable.ic_fast_scroll), null)
                }
            }
        }
    }
}
