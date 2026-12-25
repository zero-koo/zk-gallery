package com.zerokoo.gallery.feature.viewer

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.center
import androidx.compose.ui.unit.toOffset
import kotlin.math.abs

/** 손가락 하나로 시작한 끌기가 무엇이 되는지. [Turn] 은 바깥의 Pager 가 맡는다. [Nothing] 은 위로 쓴 것이다. */
private enum class Drag { Undecided, Turn, Pan, Close, Pinch, Nothing }

/**
 * 벌리기, 큰 사진 끌기, 아래로 쓸어 닫기를 가린다. 쓰지 않은 움직임은 그대로 두어 Pager 가 옆 사진으로 넘긴다.
 * [onGrab] 은 벌리거나 끌기 시작할 때, [onRelease] 는 벌리거나 끌던 손을 뗄 때 부른다. 시스템이 쓸어 닫기를 거두어 가도 [onRelease] 다.
 */
@Suppress("LongMethod", "LongParameterList", "CyclomaticComplexMethod", "CognitiveComplexMethod") // 손짓 하나를 뗄 때까지 따라가는 한 흐름이라 나누면 상태가 흩어진다.
suspend fun PointerInputScope.detectPhotoGestures(
    zoom: ZoomState,
    onTouch: () -> Unit,
    onGrab: () -> Unit,
    onClosing: (Offset) -> Unit,
    onClose: (velocity: Float) -> Unit,
    onRelease: (Velocity) -> Unit,
) = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    onTouch()
    val velocity = VelocityTracker().apply { addPointerInputChange(down) }
    var drag = Drag.Undecided
    var moved = Offset.Zero
    var cancelled: Boolean
    do {
        val event = awaitPointerEvent()
        // 시스템이 거두어 간 손짓은 이미 쓴 것으로 표시되어 온다.
        cancelled = event.changes.all { !it.pressed && it.isConsumed }
        val finger = event.changes.firstOrNull { it.pressed }
        if (event.changes.count { it.pressed } > 1 && drag != Drag.Close) {
            if (drag != Drag.Pinch) onGrab()
            drag = Drag.Pinch
            velocity.resetTracking()
            val center = event.calculateCentroid(useCurrent = false)
            if (center != Offset.Unspecified) {
                zoom.pinch(center - size.center.toOffset(), event.calculatePan(), event.calculateZoom())
            }
            event.changes.forEach { it.consume() }
        } else if (finger != null && !finger.isConsumed) {
            val change = finger.positionChange()
            velocity.addPointerInputChange(finger)
            var step = change
            if (drag == Drag.Undecided) {
                moved += change
                if (moved.getDistance() > viewConfiguration.touchSlop) {
                    val sideways = abs(moved.x) > abs(moved.y)
                    drag =
                        when {
                            zoom.isZoomed -> if (sideways && !zoom.canPan(moved.x)) Drag.Turn else Drag.Pan
                            !sideways && moved.y > 0 -> Drag.Close
                            !sideways -> Drag.Nothing
                            else -> Drag.Turn
                        }
                    if (drag == Drag.Pan || drag == Drag.Close) onGrab()
                    step = moved
                }
            }
            when (drag) {
                Drag.Pan, Drag.Pinch -> {
                    zoom.pan(step)
                    finger.consume()
                }

                Drag.Close -> {
                    onClosing(step)
                    finger.consume()
                }

                // 써 버려야 누른 것으로 세지 않는다.
                Drag.Nothing -> {
                    finger.consume()
                }

                Drag.Undecided, Drag.Turn -> {}
            }
        }
    } while (event.changes.any { it.pressed })

    when (drag) {
        Drag.Close -> if (cancelled) onRelease(Velocity.Zero) else onClose(velocity.calculateVelocity().y)
        Drag.Pan, Drag.Pinch -> onRelease(velocity.calculateVelocity())
        Drag.Undecided, Drag.Turn, Drag.Nothing -> Unit
    }
}
