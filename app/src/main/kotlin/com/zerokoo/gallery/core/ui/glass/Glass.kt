package com.zerokoo.gallery.core.ui.glass

import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.shadow.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.GlobalPositionAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.requireGraphicsContext
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.ui.LocalPhotoTransition
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal val GlowWidth = 14.dp
private val RimWidth = 1.4.dp
private val ShadowColor = Color(0xFF081024)
private val Shadows =
    listOf(
        Shadow(radius = 30.dp, color = ShadowColor.copy(alpha = 0.22f), offset = DpOffset(0.dp, 10.dp)),
        Shadow(radius = 4.dp, color = ShadowColor.copy(alpha = 0.14f), offset = DpOffset(0.dp, 1.dp)),
    )

/** 흐림이 없으면 사진의 무늬가 글과 섞인다. */
internal const val TRANSLUCENT_ALPHA = 0.88f

/** 지도는 사진보다 무늬가 옅어 조금 더 비쳐도 읽힌다. 글이 여러 줄인 판은 사진 위와 같게 둔다. */
internal const val OVER_MAP_ALPHA = 0.8f

enum class GlassKind {
    /** 글이나 아이콘을 얹는 판. */
    Pane,

    /** 글이 여러 줄인 큰 판. 더 진하고 흐려 덜 중요한 글도 읽힌다. */
    Sheet,

    /** 뒤의 것을 감싸 도드라지게 하는 맑은 물방울. 글이 읽히게 하는 바탕이 없다. */
    Droplet,
}

/**
 * [backdrop] 위에 뜨는 물방울 유리. [radius] 가 높이의 절반을 넘으면 알약이 된다.
 * 메뉴, 단추, 이름표처럼 떠 있는 것에만 쓰고 유리 위에 겹치지 않는다. 유리를 누른 것은 뒤로 새지 않는다.
 * [GlassKind.Pane] 위의 글은 `onSurface` 로 쓴다. `onSurfaceVariant` 는 대비가 모자라 [GlassKind.Sheet] 에서만 쓴다.
 */
@Composable
fun Glass(
    backdrop: Backdrop,
    radius: Dp,
    modifier: Modifier = Modifier,
    kind: GlassKind = GlassKind.Pane,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier.pointerInput(Unit) {} then
            GlassElement(backdrop, LocalPhotoTransition.current?.passing, radius, kind, LocalGlassStyle.current.of(kind)),
        Alignment.Center,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) { content() }
    }
}

private data class GlassElement(
    val backdrop: Backdrop,
    val passing: PassingPictures?,
    val radius: Dp,
    val kind: GlassKind,
    val style: GlassStyle,
) : ModifierNodeElement<GlassNode>() {
    override fun create() = GlassNode(backdrop, passing, radius, kind, style)

    override fun update(node: GlassNode) = node.change(backdrop, passing, radius, kind, style)
}

private class GlassNode(
    private var backdrop: Backdrop,
    private var passing: PassingPictures?,
    private var radius: Dp,
    private var kind: GlassKind,
    private var style: GlassStyle,
) : Modifier.Node(),
    DrawModifierNode,
    GlobalPositionAwareModifierNode {
    private var layer: GraphicsLayer? = null
    private var shadows: List<Painter> = emptyList()

    /** 그린 것의 크기와 밀도. 바뀌면 [outline] 과 효과를 다시 만든다. */
    private var drawnFor: Pair<Size, Float>? = null
    private var outline = Path()
    private var place = Offset.Unspecified

    fun change(
        backdrop: Backdrop,
        passing: PassingPictures?,
        radius: Dp,
        kind: GlassKind,
        style: GlassStyle,
    ) {
        if (radius != this.radius) shadows = emptyList()
        this.backdrop = backdrop
        this.passing = passing
        this.radius = radius
        this.kind = kind
        this.style = style
        if (!backdrop.isSeenThrough) releaseLayer()
        drawnFor = null
        invalidateDraw()
    }

    override fun onDetach() {
        releaseLayer()
        drawnFor = null
        shadows = emptyList()
    }

    private fun releaseLayer() {
        layer?.let(requireGraphicsContext()::releaseGraphicsLayer)
        layer = null
    }

    override fun onGloballyPositioned(coordinates: LayoutCoordinates) {
        if (placeIn(backdrop) != place) invalidateDraw()
    }

    private fun placeIn(backdrop: Backdrop): Offset {
        val source = backdrop.coordinates?.takeIf { it.isAttached } ?: return Offset.Unspecified
        return source.localPositionOf(requireLayoutCoordinates())
    }

    @Suppress("MagicNumber") // 빛이 놓이는 자리와 세기는 시안에 눈으로 맞춘 것이다.
    override fun ContentDrawScope.draw() {
        if (size.isEmpty()) return drawContent()
        val corner = radius.toPx().coerceAtMost(size.minDimension / 2)
        if (drawnFor != size to density) prepare(corner)
        drawShadow()
        clipPath(outline) {
            drawBody()
            drawRect(slanted(degrees = 160f, 0f to Color.White.copy(alpha = style.rim * 0.28f), 0.42f to Color.Transparent))
        }
        drawRim(corner)
        drawContent()
    }

    private fun ContentDrawScope.prepare(corner: Float) {
        outline = Path().apply { addRoundRect(RoundRect(size.toRect(), CornerRadius(corner))) }
        if (backdrop.isSeenThrough) {
            val layer = layer ?: requireGraphicsContext().createGraphicsLayer().also { layer = it }
            layer.renderEffect =
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdrop.tier == GlassTier.Refracting -> {
                        refractionEffect(
                            style,
                            size,
                            corner,
                        )
                    }

                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        blurEffect(style)
                    }

                    else -> {
                        error("API ${Build.VERSION.SDK_INT} 은 흐리게 하지 못한다")
                    }
                }.asComposeRenderEffect()
        }
        drawnFor = size to density
    }

    private fun DrawScope.drawShadow() {
        if (shadows.isEmpty()) {
            val context = requireGraphicsContext().shadowContext
            shadows = Shadows.map { context.createDropShadowPainter(RoundedCornerShape(radius), it) }
        }
        // 뒤가 비치는 판에서는 판 밑의 그림자까지 보인다.
        clipPath(outline, ClipOp.Difference) { shadows.forEach { with(it) { draw(size) } } }
    }

    private fun DrawScope.drawBody() {
        when (backdrop.tier) {
            // 휘지 않는 물방울은 테두리만 남긴다. 바탕을 칠하면 감싼 것이 가려진다.
            GlassTier.Solid -> {
                if (kind != GlassKind.Droplet) drawRect(style.tint.copy(alpha = 1f))
            }

            GlassTier.Translucent -> {
                val alpha = if (kind == GlassKind.Sheet) TRANSLUCENT_ALPHA else backdrop.opacity
                if (kind != GlassKind.Droplet) drawRect(style.tint.copy(alpha = alpha))
            }

            GlassTier.Blurred -> {
                drawBackdrop()
                drawRect(Color.White.copy(alpha = style.darkest))
                drawRect(Color.Black.copy(alpha = 1 - style.brightest))
                drawRect(style.tint)
            }

            GlassTier.Refracting -> {
                drawBackdrop()
            }
        }
    }

    private fun DrawScope.drawBackdrop() {
        val source = backdrop.layer?.takeUnless { it.isReleased }
        val layer = layer
        place = placeIn(backdrop)
        if (source == null || layer == null || place == Offset.Unspecified) return drawRect(style.tint.copy(alpha = 1f))
        layer.record {
            drawFrom(source, place)
            passing?.takeIf { it.isPassing() }?.pictures?.forEach { picture ->
                picture.layer?.takeUnless { it.isReleased }?.let { drawFrom(it, placeIn(picture)) }
            }
        }
        drawLayer(layer)
    }

    private fun DrawScope.drawFrom(
        picture: GraphicsLayer,
        place: Offset,
    ) {
        if (place != Offset.Unspecified) translate(-place.x, -place.y) { drawLayer(picture) }
    }

    @Suppress("MagicNumber") // 까닭이 [draw] 와 같다.
    private fun DrawScope.drawRim(corner: Float) {
        val width = RimWidth.toPx()
        val light = Color.White
        drawRoundRect(
            brush =
                slanted(
                    150f,
                    0f to light.copy(alpha = style.rim),
                    0.34f to light.copy(alpha = 0.12f),
                    0.62f to light.copy(alpha = 0.06f),
                    1f to light.copy(alpha = style.rim),
                ),
            topLeft = Offset(width / 2, width / 2),
            size = Size(size.width - width, size.height - width),
            cornerRadius = CornerRadius(corner - width / 2),
            style = Stroke(width),
        )
    }
}

/** [degrees] 는 위가 0 이고 시계 방향이다. 양 끝이 모서리에 닿는다. 빛은 글의 방향과 상관없이 왼쪽 위에서 온다. */
private fun DrawScope.slanted(
    degrees: Float,
    vararg stops: Pair<Float, Color>,
): Brush {
    val angle = degrees * PI.toFloat() / 180
    val direction = Offset(sin(angle), -cos(angle))
    val half = direction * ((abs(size.width * direction.x) + abs(size.height * direction.y)) / 2)
    return Brush.linearGradient(*stops, start = center - half, end = center + half)
}
