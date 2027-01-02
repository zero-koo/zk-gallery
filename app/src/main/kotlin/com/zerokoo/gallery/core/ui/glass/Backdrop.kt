package com.zerokoo.gallery.core.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireGraphicsContext

/** 유리 뒤의 그림. [backdropSource] 가 한 번 담고, 그 위의 유리들이 나눠 쓴다. */
@Stable
class Backdrop internal constructor(
    internal val tier: GlassTier,
    internal val opacity: Float = TRANSLUCENT_ALPHA,
) {
    internal var layer: GraphicsLayer? by mutableStateOf(null)
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())

    internal val isSeenThrough get() = tier >= GlassTier.Blurred
}

/**
 * 유리와 [Backdrop] 사이를 지나가는 그림들. 화면이 바뀌는 동안 모든 화면 위에 그려져 [backdropSource] 에 담기지 않는 것이다.
 * [isPassing] 인 동안에만 비친다. 끝나면 제자리에 그려져 뒤의 그림에 담긴다.
 */
@Stable
class PassingPictures(
    private val isPassing: () -> Boolean,
) {
    internal val pictures = mutableStateListOf<Backdrop>()
    internal val seen get() = if (isPassing()) pictures else emptyList()
}

/** 주지 않으면 지나가는 것이 없다. */
val LocalPassingPictures = staticCompositionLocalOf { PassingPictures { false } }

@Composable
fun rememberBackdrop(): Backdrop {
    val tier = currentGlassTier()
    return remember(tier) { Backdrop(tier) }
}

/**
 * 지도를 유리에 비출 수 있는지. 구글 지도는 `TextureView` 에 그려 앱의 그림과 함께 담기지만, 이것은 구글이 약속한 것이 아니다.
 * 지도가 다른 것에 그리면 담은 그림이 비므로 그때는 거짓으로 바꾼다.
 */
@Stable
class MapSight {
    var isSeen by mutableStateOf(true)
}

/** 앱의 모든 지도가 하나를 나눠 쓴다. 구글 지도는 그리는 법을 프로세스마다 한 번만 고른다. */
val LocalMapSight = staticCompositionLocalOf { MapSight() }

/** 지도 위에 뜨는 유리의 바탕. 지도를 담을 수 없으면 비추지 않고 거의 불투명한 판만 깐다. */
@Composable
fun rememberMapBackdrop(): Backdrop {
    val best = currentGlassTier()
    val tier = if (LocalMapSight.current.isSeen) best else minOf(best, GlassTier.Translucent)
    return remember(tier) { Backdrop(tier, OVER_MAP_ALPHA) }
}

/** 유리 뒤에 놓일 그림에 붙인다. 유리는 이 안에 두면 안 된다. 스스로를 비추게 된다. */
fun Modifier.backdropSource(backdrop: Backdrop): Modifier = if (backdrop.isSeenThrough) this then BackdropSourceElement(backdrop) else this

private data class BackdropSourceElement(
    val backdrop: Backdrop,
) : ModifierNodeElement<BackdropSourceNode>() {
    override fun create() = BackdropSourceNode(backdrop)

    override fun update(node: BackdropSourceNode) = node.move(backdrop)
}

private class BackdropSourceNode(
    private var backdrop: Backdrop,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private var coordinates: LayoutCoordinates? = null

    fun move(to: Backdrop) {
        val coordinates = coordinates
        leave()
        backdrop = to
        backdrop.layer = layer
        backdrop.coordinates = coordinates
    }

    /** 화면이 바뀔 때는 새 그림이 먼저 붙고 옛 그림이 나중에 떨어진다. 새것까지 비우면 안 된다. */
    private fun leave() {
        if (backdrop.layer !== layer) return
        backdrop.layer = null
        backdrop.coordinates = null
    }

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer().also { backdrop.layer = it }
    }

    override fun onDetach() {
        leave()
        layer?.let(requireGraphicsContext()::releaseGraphicsLayer)
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
        if (backdrop.layer === layer) backdrop.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val layer = layer ?: return drawContent()
        layer.record { this@draw.drawContent() }
        drawLayer(layer)
    }
}
