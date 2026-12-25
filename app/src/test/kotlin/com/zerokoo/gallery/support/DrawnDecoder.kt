package com.zerokoo.gallery.support

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.net.Uri
import androidx.compose.ui.unit.IntSize
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.image.PhotoPart
import com.zerokoo.gallery.core.image.VisiblePart
import com.zerokoo.gallery.core.image.WholePhoto
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.roundToInt

/** 사진의 번호로 하늘과 산을 그려 준다. 짝수는 가로, 홀수는 세로 사진이다. [broken] 에 든 번호는 읽지 못한다. */
class DrawnDecoder(
    private val broken: Set<Long> = emptySet(),
) : PhotoDecoder {
    /** 통째로 읽은 사진의 번호와 크기. */
    val read = CopyOnWriteArrayList<Pair<Long, IntSize>>()
    val parts = CopyOnWriteArrayList<VisiblePart>()

    /** 준 그림을 사진의 번호와 함께. 모두 쥐고 있으면 힙이 모자라 고른 시험에서만 모은다. */
    var given: CopyOnWriteArrayList<Pair<Long, Bitmap>>? = null

    /** 이것이 끝날 때까지 통째로 읽기를 미룬다. */
    var ready: Job = Job().apply { complete() }

    override suspend fun preview(uri: Uri): Bitmap? = if (ready.isCompleted) null else draw(uri.lastPathSegment!!.toLong(), 80, 60)

    override suspend fun whole(
        uri: Uri,
        bounds: IntSize,
    ): WholePhoto {
        val id = uri.lastPathSegment!!.toLong()
        read += id to bounds
        ready.join()
        if (id in broken) throw IOException("깨진 사진")
        val source = if (id % 2 == 0L) IntSize(4000, 3000) else IntSize(3000, 4000)
        val scale = minOf(bounds.width.toFloat() / source.width, bounds.height.toFloat() / source.height)
        return WholePhoto(draw(id, (source.width * scale).roundToInt(), (source.height * scale).roundToInt()), source)
    }

    override fun parts(
        uri: Uri,
        visible: Flow<VisiblePart>,
    ): Flow<PhotoPart> =
        visible.map {
            parts += it
            PhotoPart(checkers(), it.area)
        }

    /** 원본에서 읽은 곳이 화면을 채우는지 눈으로 볼 수 있게 바둑판을 준다. */
    private fun checkers() =
        Bitmap.createBitmap(80, 160, Bitmap.Config.ARGB_8888).also { bitmap ->
            val canvas = Canvas(bitmap)
            for (row in 0 until 8) {
                for (column in 0 until 4) {
                    val paint = Paint().apply { color = if ((row + column) % 2 == 0) Color.WHITE else Color.GRAY }
                    canvas.drawRect(column * 20f, row * 20f, (column + 1) * 20f, (row + 1) * 20f, paint)
                }
            }
        }

    private fun draw(
        id: Long,
        width: Int,
        height: Int,
    ): Bitmap =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
            given?.add(id to bitmap)
            val canvas = Canvas(bitmap)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            val hue = (id * 47 % 360).toFloat()

            fun color(
                turn: Int,
                saturation: Float,
                value: Float,
            ) = Color.HSVToColor(floatArrayOf((hue + turn) % 360, saturation, value))
            paint.shader =
                LinearGradient(0f, 0f, 0f, height.toFloat(), color(0, 0.35f, 0.95f), color(40, 0.5f, 0.75f), Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
            paint.shader = null
            paint.color = color(180, 0.45f, 0.35f)
            canvas.drawPath(
                Path().apply {
                    moveTo(0f, height * 0.8f)
                    lineTo(width * 0.35f, height * 0.5f)
                    lineTo(width * 0.6f, height * 0.72f)
                    lineTo(width * 0.8f, height * 0.58f)
                    lineTo(width.toFloat(), height * 0.75f)
                    lineTo(width.toFloat(), height.toFloat())
                    lineTo(0f, height.toFloat())
                    close()
                },
                paint,
            )
        }
}
