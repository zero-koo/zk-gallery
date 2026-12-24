package com.zerokoo.gallery.core.image

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.log2
import kotlin.math.roundToInt
import android.graphics.Rect as PixelRect

class AndroidPhotoDecoder(private val resolver: ContentResolver) : PhotoDecoder {

    override suspend fun preview(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        try {
            resolver.loadThumbnail(uri, Size(PREVIEW_PX, PREVIEW_PX), null)
        } catch (_: IOException) {
            null
        } catch (_: SecurityException) {
            null
        }
    }

    override suspend fun whole(uri: Uri, bounds: IntSize): WholePhoto = withContext(Dispatchers.IO) {
        open(uri).use { if (it.statSize > MAX_BYTES) throw IOException("너무 큰 파일") }
        var source = IntSize.Zero
        val bitmap = try {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, uri)) { decoder, info, _ ->
                source = IntSize(info.size.width, info.size.height)
                val scale = minOf(1f, bounds.width.toFloat() / source.width, bounds.height.toFloat() / source.height)
                decoder.setTargetSize(
                    (source.width * scale).roundToInt().coerceAtLeast(1),
                    (source.height * scale).roundToInt().coerceAtLeast(1),
                )
            }
        } catch (e: SecurityException) {
            throw IOException(e)
        }
        WholePhoto(bitmap, source)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun parts(uri: Uri, visible: Flow<VisiblePart>): Flow<PhotoPart> = flow {
        open(uri).use { file ->
            val turn = turnOf(file)
            val decoder = regionDecoder(file)
            try {
                emitAll(
                    visible.mapLatest { part ->
                        delay(SETTLE_MILLIS)
                        decoder.read(part, turn)
                    }.filterNotNull(),
                )
            } finally {
                decoder.recycle()
            }
        }
    }.catch { if (it !is IOException) throw it }.flowOn(Dispatchers.IO)

    private fun open(uri: Uri): ParcelFileDescriptor = try {
        resolver.openFileDescriptor(uri, "r") ?: throw FileNotFoundException()
    } catch (e: SecurityException) {
        throw IOException(e)
    }

    /** 대신 쓰라는 것은 API 31 부터 있고, 스트림으로 열면 파일이 통째로 메모리에 올라온다. */
    @Suppress("DEPRECATION")
    private fun regionDecoder(file: ParcelFileDescriptor): BitmapRegionDecoder =
        BitmapRegionDecoder.newInstance(file.fileDescriptor, false) ?: throw IOException("일부만 읽을 수 없는 형식")

    private fun BitmapRegionDecoder.read(part: VisiblePart, turn: Matrix): PhotoPart? {
        // 저장된 모양을 1로 본 자리에서 읽고, 읽은 것을 돌린다.
        val stored = part.area.turned(Matrix().also(turn::invert))
        val pixels = PixelRect(
            (stored.left * width).toInt(),
            (stored.top * height).toInt(),
            (stored.right * width).roundToInt().coerceAtMost(width),
            (stored.bottom * height).roundToInt().coerceAtMost(height),
        )
        if (pixels.isEmpty) return null
        val perScreenPixel = maxOf(pixels.width(), pixels.height()).toFloat() / maxOf(part.screen.width, part.screen.height)
        val options = BitmapFactory.Options().apply {
            // 2의 거듭제곱으로만 줄일 수 있다. 가까운 쪽을 고르면 화면 넓이의 두 배를 넘지 않는다.
            inSampleSize = 1 shl log2(perScreenPixel).roundToInt().coerceAtLeast(0)
            inPreferredConfig = Bitmap.Config.HARDWARE
        }
        val read = decodeRegion(pixels, options) ?: throw IOException("읽지 못한 자리")
        val area = Rect(
            pixels.left.toFloat() / width, pixels.top.toFloat() / height,
            pixels.right.toFloat() / width, pixels.bottom.toFloat() / height,
        )
        val upright = if (turn.isIdentity) read else Bitmap.createBitmap(read, 0, 0, read.width, read.height, turn, true)
        return PhotoPart(upright, area.turned(turn))
    }

    /** 사진 전체를 1로 본 자리에서, 저장된 모양을 바로 세우는 변환. BitmapRegionDecoder 는 사진을 돌려 주지 않는다. */
    private fun turnOf(file: ParcelFileDescriptor): Matrix {
        val (degrees, mirrored) = when (
            ExifInterface(file.fileDescriptor).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        ) {
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> 0f to true
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f to false
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> 180f to true
            ExifInterface.ORIENTATION_TRANSPOSE -> 270f to true
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f to false
            ExifInterface.ORIENTATION_TRANSVERSE -> 90f to true
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f to false
            else -> 0f to false
        }
        return Matrix().apply {
            if (mirrored) postScale(-1f, 1f, 0.5f, 0.5f)
            postRotate(degrees, 0.5f, 0.5f)
        }
    }

    private fun Rect.turned(by: Matrix): Rect {
        val corners = floatArrayOf(left, top, right, bottom)
        by.mapPoints(corners)
        return Rect(
            minOf(corners[0], corners[2]).coerceIn(0f, 1f), minOf(corners[1], corners[3]).coerceIn(0f, 1f),
            maxOf(corners[0], corners[2]).coerceIn(0f, 1f), maxOf(corners[1], corners[3]).coerceIn(0f, 1f),
        )
    }

    private companion object {
        const val PREVIEW_PX = 512
        const val MAX_BYTES = 4L * 1024 * 1024 * 1024
        const val SETTLE_MILLIS = 100L
    }
}
