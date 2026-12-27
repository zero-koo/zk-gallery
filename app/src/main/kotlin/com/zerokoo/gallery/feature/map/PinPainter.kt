package com.zerokoo.gallery.feature.map

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Region
import android.graphics.Shader
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toRect
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.theme.LightColors
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 핀의 그림. 핀이 가리키는 곳은 가로의 가운데, 세로의 [tip] 배 되는 자리다. */
class PinPicture(
    val bitmap: Bitmap,
    val tip: Float,
    val shape: PinShape,
)

/** 그림자를 뺀 핀의 모양. 자리는 핀이 가리키는 곳에서 떨어진 픽셀이다. [solid] 는 물방울과 장수이고, 둥근 머리의 가운데는 [rise] 만큼 위에 있다. */
class PinShape(
    private val solid: Region,
    private val rise: Float,
    private val radius: Float,
) {
    /** 핀에서 떨어진 픽셀. 핀 위면 0 이다. */
    fun distanceTo(
        x: Int,
        y: Int,
    ): Float = if (solid.contains(x, y)) 0f else (hypot(x.toFloat(), y + rise) - radius).coerceAtLeast(1f)
}

/**
 * 물방울 모양의 핀을 그린다. 둥근 사진, 흰 테두리, 오른쪽 위의 장수다. 고른 핀은 테두리와 장수가 파랗다.
 * 지도의 핀은 그림이어야 해서 Compose 로 그리지 않는다. 핀은 흰 물체라서 라이트와 다크에서 같다.
 */
class PinPainter(
    context: Context,
) {
    /** `Canvas` 에도 `density` 가 있어 이름을 다르게 둔다. */
    private val pxPerDp = context.resources.displayMetrics.density
    private val font = ResourcesCompat.getFont(context, R.font.barlow_semi_condensed_digits)

    /** 핀은 글자를 따라 커지지 않으므로 장수도 조금만 커진다. */
    private val fontScale =
        context.resources.configuration.fontScale
            .coerceIn(1f, MAX_FONT_SCALE)
    private val blue = LightColors.primary.toArgb()
    private val black = LightColors.secondaryContainer.toArgb()

    /** 사진이 차지하는 픽셀. 썸네일의 크기를 고를 때 쓴다. */
    fun photoPx(
        count: Int,
        selected: Boolean,
    ): Int = ((diameter(count, selected) - BORDER * 2) * pxPerDp).roundToInt()

    /** [photo] 가 null 이면 자리만 회색으로 둔다. [label] 이 null 이면 장수를 적지 않는다. */
    fun paint(
        photo: Bitmap?,
        count: Int,
        label: String?,
        selected: Boolean,
    ): PinPicture {
        val radius = diameter(count, selected) / 2 * pxPerDp
        val corner = CORNER * pxPerDp * (radius / (MAX_DIAMETER / 2 * pxPerDp))
        val center = MARGIN * pxPerDp + radius
        val tip = center + radius * sqrt(2f) - corner * (sqrt(2f) - 1)
        val height = tip + MARGIN * pxPerDp
        val bitmap = createBitmap(ceil(center * 2).toInt(), ceil(height).toInt())
        val canvas = Canvas(bitmap)

        val body =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (selected) blue else Color.WHITE
                setShadowLayer(SHADOW_BLUR * pxPerDp, 0f, SHADOW_DROP * pxPerDp, SHADOW)
            }
        val drop = drop(center, radius, corner)
        canvas.drawPath(drop, body)

        val hole = radius - BORDER * pxPerDp
        val filling =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                color = EMPTY
                if (photo != null) shader = photo.filling(center, hole)
            }
        canvas.drawCircle(center, center, hole, filling)
        val solid = Region().apply { setPath(drop, Region(0, 0, bitmap.width, bitmap.height)) }
        if (label != null) {
            solid.union(canvas.drawBadge(label, center + radius * BADGE_RIGHT, center - radius * BADGE_UP, selected))
        }
        solid.translate(-center.roundToInt(), -tip.roundToInt())
        return PinPicture(bitmap, tip / bitmap.height, PinShape(solid, tip - center, radius))
    }

    /** 세 모서리가 둥근 정사각형을 45도 돌려 남은 모서리가 아래를 가리키게 한 것이다. */
    private fun drop(
        center: Float,
        radius: Float,
        corner: Float,
    ): Path {
        val radii = floatArrayOf(radius, radius, radius, radius, corner, corner, radius, radius)
        val square = RectF(center - radius, center - radius, center + radius, center + radius)
        val turn = Matrix().apply { setRotate(CORNER_DOWN, center, center) }
        return Path().apply {
            addRoundRect(square, radii, Path.Direction.CW)
            transform(turn)
        }
    }

    private fun Bitmap.filling(
        center: Float,
        radius: Float,
    ): Shader {
        val scale = radius * 2 / minOf(width, height)
        val fit =
            Matrix().apply {
                setScale(scale, scale)
                postTranslate(center - width * scale / 2, center - height * scale / 2)
            }
        return BitmapShader(this, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(fit) }
    }

    /** 장수를 적고 그 자리를 준다. */
    private fun Canvas.drawBadge(
        label: String,
        x: Float,
        y: Float,
        selected: Boolean,
    ): Rect {
        val text =
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                typeface = font
                textSize = BADGE_TEXT * pxPerDp * fontScale
                textAlign = Paint.Align.CENTER
            }
        val halfHeight = BADGE_HEIGHT / 2 * pxPerDp * fontScale
        val halfWidth = maxOf(text.measureText(label) / 2 + BADGE_PADDING * pxPerDp, halfHeight)
        val border = 2 * pxPerDp
        // 자리가 많은 장수는 그림 밖으로 나가지 않게 왼쪽으로 민다.
        val middle = minOf(x, width - halfWidth - border)

        val inner = RectF(middle - halfWidth, y - halfHeight, middle + halfWidth, y + halfHeight)
        val outer = RectF(inner).apply { inset(-border, -border) }

        fun plate(
            place: RectF,
            fill: Int,
        ) = drawRoundRect(place, place.height() / 2, place.height() / 2, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = fill })
        plate(outer, Color.WHITE)
        plate(inner, if (selected) blue else black)
        drawText(label, middle, y - (text.ascent() + text.descent()) / 2, text)
        return outer.toRect()
    }

    /** 장수가 많을수록 조금 크다. 고른 것은 한 장이어도 크다. */
    private fun diameter(
        count: Int,
        selected: Boolean,
    ): Float {
        val byCount = (MIN_DIAMETER + GROWTH * (sqrt(count.toFloat()) - 1)).coerceAtMost(MAX_DIAMETER)
        return if (selected) maxOf(byCount, SELECTED_DIAMETER) else byCount
    }

    private companion object {
        const val MIN_DIAMETER = 54f
        const val MAX_DIAMETER = 96f
        const val SELECTED_DIAMETER = 86f
        const val GROWTH = 3
        const val BORDER = 3.5f
        const val CORNER = 8f
        const val CORNER_DOWN = 45f

        /** 장수는 사진의 가운데에서 반지름의 이만큼 오른쪽 위에 있다. */
        const val BADGE_RIGHT = 0.73f
        const val BADGE_UP = 0.78f
        const val BADGE_TEXT = 16
        const val BADGE_HEIGHT = 22f
        const val BADGE_PADDING = 7
        const val MAX_FONT_SCALE = 1.3f

        /** 그림자와 장수가 들어갈 둘레. */
        const val MARGIN = 14f
        const val EMPTY = 0xFFEBEFF6.toInt()
        const val SHADOW = 0x55081024
        const val SHADOW_BLUR = 7
        const val SHADOW_DROP = 3
    }
}
