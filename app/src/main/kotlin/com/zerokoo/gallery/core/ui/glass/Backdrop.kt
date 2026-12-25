package com.zerokoo.gallery.core.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
class Backdrop internal constructor(internal val tier: GlassTier) {
    internal var layer: GraphicsLayer? by mutableStateOf(null)
    internal var coordinates: LayoutCoordinates? by mutableStateOf(null, neverEqualPolicy())

    internal val isSeenThrough get() = tier >= GlassTier.Blurred
}

@Composable
fun rememberBackdrop(): Backdrop {
    val tier = currentGlassTier()
    return remember(tier) { Backdrop(tier) }
}

/** 유리 뒤에 놓일 그림에 붙인다. 유리는 이 안에 두면 안 된다. 스스로를 비추게 된다. */
fun Modifier.backdropSource(backdrop: Backdrop): Modifier =
    if (backdrop.isSeenThrough) this then BackdropSourceElement(backdrop) else this

private data class BackdropSourceElement(val backdrop: Backdrop) : ModifierNodeElement<BackdropSourceNode>() {
    override fun create() = BackdropSourceNode(backdrop)
    override fun update(node: BackdropSourceNode) = node.move(backdrop)
}

private class BackdropSourceNode(private var backdrop: Backdrop) : Modifier.Node(), DrawModifierNode, GlobalPositionAwareModifierNode {

    private var layer: GraphicsLayer? = null

    fun move(to: Backdrop) {
        backdrop.layer = null
        to.coordinates = backdrop.coordinates
        backdrop = to
        backdrop.layer = layer
    }

    override fun onAttach() {
        layer = requireGraphicsContext().createGraphicsLayer().also { backdrop.layer = it }
    }

    override fun onDetach() {
        backdrop.layer = null
        backdrop.coordinates = null
        layer?.let(requireGraphicsContext()::releaseGraphicsLayer)
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        backdrop.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        val layer = layer ?: return drawContent()
        layer.record { this@draw.drawContent() }
        drawLayer(layer)
    }
}
