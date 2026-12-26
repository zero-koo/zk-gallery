package com.zerokoo.gallery.core.image

import android.content.ContentProviderClient
import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.os.RemoteException
import android.provider.MediaStore
import android.util.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.isActive
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.log2
import kotlin.math.roundToInt
import android.graphics.Rect as PixelRect

class AndroidPhotoDecoder(
    private val resolver: ContentResolver,
) : PhotoDecoder {
    /** 한 장을 읽는 동안 푼 그림이 수십 MB 를 쓴다. 넘길 때 세 장을 함께 읽으면 그만큼 겹친다. */
    private val oneByOne = Dispatchers.IO.limitedParallelism(1)

    override suspend fun preview(uri: Uri): Bitmap? =
        readApart(Dispatchers.IO) {
            try {
                // 다른 앱의 주소에는 만들어 둔 것이 없어 원본을 두 번 읽게 된다.
                if (uri.authority == MediaStore.AUTHORITY) resolver.loadThumbnail(uri, Size(PREVIEW_PX, PREVIEW_PX), null) else null
            } catch (_: IOException) {
                null
            } catch (_: SecurityException) {
                null
            }
        }

    override suspend fun whole(
        uri: Uri,
        bounds: IntSize,
    ): WholePhoto =
        readApart(oneByOne) {
            val file = open(uri) { openAssetFile(uri, "r") }
            var source = IntSize.Zero
            val bitmap =
                file.use {
                    if (file.parcelFileDescriptor.statSize > MAX_BYTES) throw IOException("너무 큰 파일")
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource { file }) { decoder, info, _ ->
                        source = IntSize(info.size.width, info.size.height)
                        if (source.width.toLong() * source.height > MAX_PIXELS) throw IOException("너무 큰 그림")
                        decoder.shrink(source, bounds)
                    }
                }
            // 빠르게 넘기면 다 읽기 전에 지나간다. 아무도 받지 않는 그림이 GC 를 기다리지 않게 한다.
            if (!currentCoroutineContext().isActive) bitmap.recycle()
            WholePhoto(bitmap, source)
        }

    private fun ImageDecoder.shrink(
        source: IntSize,
        bounds: IntSize,
    ) {
        val fitting = minOf(1f, bounds.width.toFloat() / source.width, bounds.height.toFloat() / source.height)
        val sample = if (source.width.toLong() * source.height > BIG_PIXELS) cleanSample(fitting) else null
        if (sample != null) {
            setTargetSampleSize(sample)
        } else {
            setTargetSize(
                (source.width * fitting).roundToInt().coerceAtLeast(1),
                (source.height * fitting).roundToInt().coerceAtLeast(1),
            )
        }
    }

    /**
     * 2, 4, 8분의 1 로는 읽으면서 줄인다. 그보다 조금이라도 크게 읽으면 한 단계 큰 그림을 푼 뒤에 다시 줄여, 읽는 동안 몇 배를 쓴다.
     * 화면이 그보다 [NEARLY] 배까지만 크면 그 크기로 읽는다. 아니면 null.
     */
    private fun cleanSample(fitting: Float): Int? = CLEAN_SAMPLES.firstOrNull { fitting * it > 1f && fitting * it < NEARLY }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun parts(
        uri: Uri,
        visible: Flow<VisiblePart>,
    ): Flow<PhotoPart> =
        flow {
            open(uri) { openFile(uri, "r") }.use { file ->
                val turn = turnOf(file)
                val decoder = regionDecoder(file)
                try {
                    emitAll(
                        visible
                            .mapLatest { part ->
                                delay(SETTLE_MILLIS)
                                decoder.read(part, turn).also { if (!currentCoroutineContext().isActive) it?.bitmap?.recycle() }
                            }.filterNotNull(),
                    )
                } finally {
                    decoder.recycle()
                }
            }
        }.catch { if (it !is IOException) throw it }.readApart(Dispatchers.IO)

    /**
     * 주소는 다른 앱의 것일 수 있다. [ContentResolver] 로 열면 읽는 동안 그 앱이 죽을 때 안드로이드가 이 앱도 죽인다. 파일만 받고 연결을 놓는다.
     * 그 앱이 던진 예외도 그대로 온다. 권한이 끝난 것도, 그 앱의 버그도 읽지 못한 것으로 본다.
     */
    private fun <T> open(
        uri: Uri,
        read: ContentProviderClient.() -> T?,
    ): T =
        try {
            resolver.acquireUnstableContentProviderClient(uri)?.use(read) ?: throw FileNotFoundException()
        } catch (e: RemoteException) {
            throw IOException(e)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: RuntimeException, // 무엇이 올지 그 앱이 정한다.
        ) {
            throw IOException(e)
        }

    /** 대신 쓰라는 것은 API 31 부터 있고, 스트림으로 열면 파일이 통째로 메모리에 올라온다. */
    @Suppress(
        "DEPRECATION",
        "UnreachableCode", // SDK 는 null 을 주지 않는다고 적었다. 기기마다 디코더가 달라 그 약속에 기대지 않는다.
    )
    private fun regionDecoder(file: ParcelFileDescriptor): BitmapRegionDecoder =
        BitmapRegionDecoder.newInstance(file.fileDescriptor, false) ?: throw IOException("일부만 읽을 수 없는 형식")

    private fun BitmapRegionDecoder.read(
        part: VisiblePart,
        turn: Matrix,
    ): PhotoPart? {
        // 저장된 모양을 1로 본 자리에서 읽고, 읽은 것을 돌린다.
        val stored = part.area.turned(Matrix().also(turn::invert))
        val pixels =
            PixelRect(
                (stored.left * width).toInt(),
                (stored.top * height).toInt(),
                (stored.right * width).roundToInt().coerceAtMost(width),
                (stored.bottom * height).roundToInt().coerceAtMost(height),
            )
        if (pixels.isEmpty) return null
        val perScreenPixel = maxOf(pixels.width(), pixels.height()).toFloat() / maxOf(part.screen.width, part.screen.height)
        val options =
            BitmapFactory.Options().apply {
                // 2의 거듭제곱으로만 줄일 수 있다. 가까운 쪽을 고르면 화면 넓이의 두 배를 넘지 않는다.
                inSampleSize = 1 shl log2(perScreenPixel).roundToInt().coerceAtLeast(0)
                inPreferredConfig = Bitmap.Config.HARDWARE
            }
        val read = decodeRegion(pixels, options) ?: throw IOException("읽지 못한 자리")
        val area =
            Rect(
                pixels.left.toFloat() / width,
                pixels.top.toFloat() / height,
                pixels.right.toFloat() / width,
                pixels.bottom.toFloat() / height,
            )
        val upright = if (turn.isIdentity) read else Bitmap.createBitmap(read, 0, 0, read.width, read.height, turn, true)
        if (upright !== read) read.recycle()
        return PhotoPart(upright, area.turned(turn))
    }

    /** 사진 전체를 1로 본 자리에서, 저장된 모양을 바로 세우는 변환. BitmapRegionDecoder 는 사진을 돌려 주지 않는다. */
    private fun turnOf(file: ParcelFileDescriptor): Matrix {
        val (degrees, mirrored) =
            when (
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
        val (x1, y1, x2, y2) = corners
        return Rect(
            minOf(x1, x2).coerceIn(0f, 1f),
            minOf(y1, y2).coerceIn(0f, 1f),
            maxOf(x1, x2).coerceIn(0f, 1f),
            maxOf(y1, y2).coerceIn(0f, 1f),
        )
    }

    private companion object {
        val CLEAN_SAMPLES = listOf(2, 4, 8)
        const val PREVIEW_PX = 512
        const val NEARLY = 1.2f

        /** 화면 캡처처럼 글이 든 작은 그림은 흐려지지 않게 그대로 읽는다. */
        const val BIG_PIXELS = 8_000_000
        const val MAX_BYTES = 4L * 1024 * 1024 * 1024

        /**
         * 2억 화소 카메라의 사진은 열린다. 다른 앱은 기기의 사진으로도 못된 그림을 넣을 수 있어 어디서 온 것이든 같다.
         * 줄마다 읽을 수 없게 담은 PNG 는 줄여 보여도 통째로 푼다. 9억 화소 하나가 2.7GB 를 썼다.
         */
        const val MAX_PIXELS = 250_000_000L
        const val SETTLE_MILLIS = 100L
    }
}
