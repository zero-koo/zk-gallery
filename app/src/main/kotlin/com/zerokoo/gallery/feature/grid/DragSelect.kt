package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 격자의 위나 아래에서 이 안으로 끌면 격자가 넘어간다. */
private val EdgeHeight = 72.dp

/** 끝까지 끌었을 때 1초에 넘어가는 높이. */
private val EdgeSpeed = 2_400.dp

private const val NANOS_PER_SECOND = 1e9f

/** 길게 누른 채 끌어서, 누른 사진부터 손가락이 있는 사진까지 고르는 동안. */
class DragSelect(
    private val grid: LazyGridState,
    private val scope: CoroutineScope,
    private val items: () -> GridItems,
) {
    private class Drag(
        val from: Long,
        val base: Set<Long>,
        var to: Long,
        val onSelect: (Set<Long>) -> Unit,
    )

    private var drag: Drag? = null
    private var finger = Offset.Zero
    private var speed = 0f
    private var scrolling: Job? = null

    val isActive get() = drag != null

    /** [base] 는 누르기 전에 골라 둔 것이다. 되짚어 끌어도 남는다. */
    fun start(
        photoId: Long,
        base: Set<Long>,
        onSelect: (Set<Long>) -> Unit,
    ) {
        drag = Drag(photoId, base, photoId, onSelect)
        onSelect(base + photoId)
    }

    /** [speed] 는 1초에 넘길 픽셀이다. 위로 넘기면 음수다. */
    fun moveTo(
        finger: Offset,
        speed: Float,
    ) {
        this.finger = finger
        this.speed = speed
        extend()
        if (speed == 0f) {
            scrolling?.cancel()
        } else if (scrolling?.isActive != true) {
            scrolling = scope.launch { scroll() }
        }
    }

    fun end() {
        scrolling?.cancel()
        drag = null
    }

    private suspend fun scroll() {
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            // 격자의 끝에 닿았다.
            if (grid.dispatchRawDelta(speed * (now - last) / NANOS_PER_SECOND) == 0f) return
            extend()
            last = now
        }
    }

    private fun extend() {
        val drag = drag ?: return
        val items = items()
        val to = grid.photoAt(finger)?.id ?: return
        if (to == drag.to) return
        // 끄는 사이에 지워졌을 수 있다.
        val start = items.itemOf(drag.from) ?: return end()
        val end = items.itemOf(to) ?: return
        drag.to = to
        drag.onSelect(drag.base + (minOf(start, end)..maxOf(start, end)).mapNotNull { items.photoAt(it)?.mediaStoreId })
    }
}

/** [DragSelect.start] 를 부른 뒤로 손을 뗄 때까지 끄는 것을 격자가 넘어가는 데 쓰지 않는다. 벌리기가 가져간 손짓이면 그만둔다. [origin] 은 격자의 여백 안쪽이 시작하는 곳이고, 끄는 사이에 알림줄이 사라지면 바뀐다. */
@Suppress("CognitiveComplexMethod") // 손짓 하나를 뗄 때까지 따라가는 한 흐름이라 나누면 상태가 흩어진다.
fun Modifier.dragSelect(
    drag: DragSelect,
    origin: () -> Offset,
): Modifier =
    pointerInput(drag) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            // 낭독기의 길게 누르기는 손짓 없이 시작한다.
            drag.end()
            // 길게 누른 손가락의 떨림은 끄는 것이 아니다. 끝줄을 누르고 있으면 격자가 저절로 넘어간다.
            var dragging = false
            try {
                do {
                    // 넘기기보다 먼저 보아야 격자가 따라 넘어가지 않는다.
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.any { it.isConsumed }) drag.end()
                    val finger = event.changes.firstOrNull { it.id == down.id && it.pressed }
                    if (drag.isActive && finger != null) {
                        if ((finger.position - down.position).getDistance() > viewConfiguration.touchSlop) dragging = true
                        if (dragging) {
                            val start = origin()
                            val at = finger.position - start
                            drag
                                .moveTo(
                                    at,
                                    edgeSpeed(at.y, size.height - start.y, EdgeHeight.toPx()) * EdgeSpeed.toPx(),
                                )
                        }
                        finger.consume()
                    }
                } while (event.changes.any { it.pressed })
            } finally {
                drag.end()
            }
        }
    }

/** 가운데는 0, 끝에 가까울수록 빨라져 아래 끝은 1, 위 끝은 -1 이다. */
internal fun edgeSpeed(
    y: Float,
    height: Float,
    edge: Float,
): Float {
    val above = ((edge - y) / edge).coerceIn(0f, 1f)
    val below = ((y - (height - edge)) / edge).coerceIn(0f, 1f)
    return below * below - above * above
}
