package com.zerokoo.gallery.feature.viewer

import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.util.lerp
import com.zerokoo.gallery.core.image.VisiblePart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 이보다 크게 보면 화면 크기로 줄인 그림으로는 모자라 보이는 곳만 원본에서 읽는다. */
private const val SHARP_FROM = 2f
private const val DOUBLE_TAP = 3f
private const val AT_LEAST = 4f

/** 사진의 어디를 보는지. [center] 는 화면의 가운데에 놓인 곳이 사진의 가운데에서 떨어진 거리이고, 커진 사진의 너비가 1이다. */
private data class Seen(
    val scale: Float,
    val center: Offset,
)

private val WHOLE = Seen(1f, Offset.Zero)

/**
 * 한 장을 얼마나 크게, 어디를 보는지. 자리는 모두 화면 가운데에서 잰다.
 * [wanted] 는 화면의 크기가 바뀔 때 보여 주려 한 곳이다. 새 화면에서 가장자리에 막혀 다 가지 못해도, 움직이지 않고 돌아오면 다시 그곳이다.
 */
class ZoomState private constructor(
    private var wanted: Seen,
) {
    constructor() : this(WHOLE)

    /** [wanted] 를 보여 주려고 놓은 배율과 자리. 지금과 다르면 그 뒤에 움직인 것이다. */
    private var placed = 1f to Offset.Zero

    /** 1이면 사진 전체가 화면에 든다. */
    var scale by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set

    private var screen by mutableStateOf(Size.Zero)
    private var photo by mutableStateOf(Size.Zero)
    private var max by mutableFloatStateOf(AT_LEAST)

    val isZoomed get() = scale > 1f

    private val seen: Seen
        get() =
            when {
                scale to offset == placed -> wanted

                // 원본을 읽기 전에도 벌릴 수 있다.
                photo.isEmpty() -> Seen(scale, wanted.center)

                else -> Seen(scale, -offset / (photo.width * scale))
            }

    /** [source] 는 원본의 크기다. 원본의 한 점이 화면의 한 점이 될 때까지 키울 수 있다. */
    fun fit(
        screen: Size,
        source: IntSize,
    ) {
        val fit = minOf(screen.width / source.width, screen.height / source.height)
        wanted = seen
        this.screen = screen
        photo = Size(source.width * fit, source.height * fit)
        max = maxOf(AT_LEAST, 1f / fit)
        scale = wanted.scale.coerceAtMost(max)
        offset = (-wanted.center * (photo.width * scale)).within(scale)
        placed = scale to offset
    }

    /** 두 손가락의 가운데 [center] 에 있던 곳이 손가락을 따라간다. 1보다 작아진 것은 손을 뗄 때 [settle] 이 되돌린다. */
    fun pinch(
        center: Offset,
        pan: Offset,
        by: Float,
    ) {
        val next = (scale * by).coerceIn(SHRUNK, max)
        offset = (center - (center - offset) * (next / scale) + pan).within(next)
        scale = next
    }

    fun pan(by: Offset) {
        offset = (offset + by).within(scale)
    }

    /** 옆으로 [dx] 만큼 끌 때 보이지 않던 곳이 더 나오는지. 아니면 옆 사진으로 넘긴다. */
    fun canPan(dx: Float): Boolean {
        val room = room(scale).x
        return if (dx > 0) offset.x < room - 0.5f else offset.x > -room + 0.5f
    }

    suspend fun settle() {
        if (scale < 1f) zoomTo(1f, Offset.Zero)
    }

    /** 전체를 보고 있으면 [at] 을 크게, 아니면 다시 전체로. */
    suspend fun toggle(at: Offset) {
        if (isZoomed) zoomTo(1f, Offset.Zero) else zoomTo(DOUBLE_TAP, (at - (at - offset) * (DOUBLE_TAP / scale)).within(DOUBLE_TAP))
    }

    fun reset() {
        scale = 1f
        offset = Offset.Zero
        wanted = WHOLE
        placed = scale to offset
    }

    suspend fun fling(velocity: Velocity) =
        coroutineScope {
            launch { slide(velocity.x) { Offset(it, 0f) } }
            launch { slide(velocity.y) { Offset(0f, it) } }
        }

    private suspend fun slide(
        velocity: Float,
        along: (Float) -> Offset,
    ) {
        var last = 0f
        AnimationState(0f, velocity).animateDecay(exponentialDecay()) {
            val before = offset
            pan(along(value - last))
            last = value
            if (offset == before && abs(value) > 1f) cancelAnimation()
        }
    }

    private suspend fun zoomTo(
        target: Float,
        to: Offset,
    ) {
        val (fromScale, fromOffset) = scale to offset
        animate(0f, 1f) { progress, _ ->
            scale = lerp(fromScale, target, progress)
            offset = Offset(lerp(fromOffset.x, to.x, progress), lerp(fromOffset.y, to.y, progress))
        }
    }

    /** 원본으로 다시 읽을 곳. 지금 그림으로 넉넉하면 null. */
    val sharpPart: VisiblePart?
        get() {
            if (scale <= SHARP_FROM || photo.isEmpty()) return null
            val whole = photo * scale
            val left = (whole.width - screen.width) / 2 - offset.x
            val top = (whole.height - screen.height) / 2 - offset.y
            val area = Rect(left, top, left + screen.width, top + screen.height).intersect(Rect(Offset.Zero, whole))
            return VisiblePart(
                Rect(area.left / whole.width, area.top / whole.height, area.right / whole.width, area.bottom / whole.height),
                IntSize(area.width.roundToInt(), area.height.roundToInt()),
            )
        }

    /** 사진이 화면 밖으로 나간 만큼만 움직일 수 있다. */
    private fun room(scale: Float) =
        Offset(
            ((photo.width * scale - screen.width) / 2).coerceAtLeast(0f),
            ((photo.height * scale - screen.height) / 2).coerceAtLeast(0f),
        )

    private fun Offset.within(scale: Float): Offset {
        val room = room(scale)
        return Offset(x.coerceIn(-room.x, room.x), y.coerceIn(-room.y, room.y))
    }

    companion object {
        val Saver =
            listSaver<ZoomState, Float>(
                save = { it.seen.run { if (scale > 1f) listOf(scale, center.x, center.y) else emptyList() } },
                restore = { (scale, x, y) -> ZoomState(Seen(scale, Offset(x, y))) },
            )

        /** 오므릴 때 여기까지는 화면보다 작아진다. */
        private const val SHRUNK = 0.7f
    }
}
