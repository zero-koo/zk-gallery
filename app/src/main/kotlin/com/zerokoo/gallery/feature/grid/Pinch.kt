package com.zerokoo.gallery.feature.grid

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import com.zerokoo.gallery.data.model.Density
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.sqrt

/** 이보다 작게 움직인 것은 열 수를 바꾸려는 것이 아니다. */
private const val MIN_CHANGE = 0.15f

/** 손가락을 아무리 벌리거나 오므려도 이 사이로만 따라간다. */
private const val SMALLEST = 0.25f
private const val BIGGEST = 3f

/** [scale] 배로 벌렸다 놓았을 때 [choices] 가운데 고를 열 수. 손을 뗀 크기에 가장 가까운 것이고, 바꾸려는 쪽으로 적어도 한 단계는 간다. */
fun Density.afterPinch(
    scale: Float,
    choices: List<Density>,
): Density {
    if (abs(scale - 1f) < MIN_CHANGE) return this
    return choices
        .filter { if (scale > 1f) it.columns < columns else it.columns > columns }
        .minByOrNull { abs(ln(it.columns * scale / columns)) }
        ?: this
}

/** 두 손가락 사이에 있던 사진. 그 위에서 높이의 [part] 만큼 내려온 곳이 격자의 [y] 에 있었다. */
class HeldPhoto(
    val id: Long,
    val y: Float,
    val part: Float,
)

/**
 * 벌리고 오므리는 동안 격자를 그리는 크기. 다시 놓지 않고 그리기만 바꿔야 끊기지 않는다.
 * 손을 떼고 새 열 수로 놓일 때까지는 그 크기로 [held] 를 들고 기다린다.
 */
class PinchState(
    private val scope: CoroutineScope,
) {
    /** 두 손가락이 벌어진 배율. */
    var fingers = 1f
        private set

    var scale by mutableFloatStateOf(1f)
        private set

    /** 두 손가락의 가운데. 크기를 바꿔도 이 점은 움직이지 않는다. */
    var center by mutableStateOf(Offset.Zero)
        private set

    private var held: HeldPhoto? = null
    private var touching = false
    private var startScale = 1f
    private var settling: Job? = null

    fun start(at: Offset) {
        // 제 크기로 돌아가던 중이면 보이는 대로 이어 간다. 그때 가운데까지 옮기면 그림이 튄다.
        if (settling?.isActive != true) center = at
        settling?.cancel()
        touching = true
        fingers = 1f
        startScale = scale
    }

    /** 줄일 때는 손가락보다 덜 줄여야 둘레가 덜 빈다. */
    fun zoomBy(zoom: Float) {
        fingers = (fingers * zoom).coerceIn(SMALLEST, BIGGEST)
        scale = startScale * if (fingers < 1f) sqrt(fingers) else fingers
    }

    /** 손을 뗐다. 열 수가 바뀌면 [photo] 를 들고 [relaid] 를 기다리고, 바뀌지 않으면(null) 제 크기로 돌아간다. */
    fun end(photo: HeldPhoto?) {
        touching = false
        held = photo
        if (photo == null) settle()
    }

    /** 칸이 [cellRatio] 분의 1 이 되게 다시 놓였다. 보이던 크기에서 이어서 제 크기로 돌아간다. 들고 있던 사진을 준다. 벌려서 바뀐 것이 아니면 null 이다. */
    fun relaid(cellRatio: Float): HeldPhoto? {
        if (held == null) return null
        scale *= cellRatio
        startScale *= cellRatio
        if (!touching) settle()
        return held.also { held = null }
    }

    private fun settle() {
        settling?.cancel()
        settling = scope.launch { animate(scale, 1f) { value, _ -> scale = value } }
    }
}

/** [onEnd] 는 손을 뗄 때 부른다. 처음 받은 것을 계속 쓴다. 다시 받을 때마다 갈아 끼우면 벌리던 것이 끊긴다. */
@Suppress("CognitiveComplexMethod") // 손짓 하나를 뗄 때까지 따라가는 한 흐름이라 나누면 상태가 흩어진다.
fun Modifier.pinch(
    state: PinchState,
    onEnd: () -> Unit,
): Modifier =
    this
        .pointerInput(state) {
            awaitEachGesture {
                // 넘기기보다 먼저 보아야 두 번째 손가락이 닿은 뒤로 격자가 따라 넘어가지 않는다.
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                var pinching = false
                var cancelled: Boolean
                do {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    // 시스템이 거두어 간 손짓은 이미 쓴 것으로 표시되어 온다.
                    cancelled = event.changes.any { it.isConsumed }
                    val down = event.changes.filter { it.pressed }
                    if (down.size > 1) {
                        // calculateCentroid 는 방금 닿은 손가락을 세지 않는다.
                        if (!pinching) state.start(down.fold(Offset.Zero) { sum, finger -> sum + finger.position } / down.size.toFloat())
                        pinching = true
                        state.zoomBy(event.calculateZoom())
                    }
                    if (pinching) event.changes.forEach { it.consume() }
                } while (event.changes.any { it.pressed })
                if (pinching) {
                    if (cancelled) state.end(null) else onEnd()
                }
            }
        }.graphicsLayer {
            scaleX = state.scale
            scaleY = state.scale
            transformOrigin = TransformOrigin(state.center.x / size.width, state.center.y / size.height)
        }
