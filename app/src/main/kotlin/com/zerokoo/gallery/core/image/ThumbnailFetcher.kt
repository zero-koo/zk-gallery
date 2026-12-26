package com.zerokoo.gallery.core.image

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Point
import android.graphics.Rect
import android.os.Bundle
import android.os.CancellationSignal
import android.util.Size
import coil3.ImageLoader
import coil3.asImage
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.ImageFetchResult
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import java.io.FileNotFoundException
import java.io.IOException
import kotlin.math.roundToInt

/**
 * 디스크에 둔 것, 기기가 만들어 둔 썸네일, 원본의 순서로 찾는다.
 * 기기의 썸네일은 화면 너비의 절반쯤이라 큰 칸에는 모자란다. 그때만 원본을 읽는다.
 * 만드는 동안 쓴 비트맵은 바로 놓는다. GC 에 맡기면 빠르게 넘기는 동안 쌓인다.
 */
class ThumbnailFetcher(
    private val thumbnail: Thumbnail,
    private val resolver: ContentResolver,
    private val cache: ThumbnailCache,
    private val dispatcher: CoroutineDispatcher,
) : Fetcher {
    private val px = thumbnail.size.px

    override suspend fun fetch(): FetchResult {
        cache.open(thumbnail.key)?.let { saved ->
            return SourceFetchResult(
                source = ImageSource(saved.data, cache.fileSystem, thumbnail.key, closeable = saved),
                mimeType = null,
                dataSource = DataSource.DISK,
            )
        }
        val ready =
            readApart(dispatcher) {
                val square = systemThumbnail() ?: square(ImageDecoder.createSource(resolver, thumbnail.uri))
                val coroutine = currentCoroutineContext()
                if (!coroutine.isActive) square.recycle()
                coroutine.ensureActive()
                cache.write(thumbnail.key, square)
                // 하드웨어 비트맵으로 넘겨야 넘기는 동안 그리는 스레드가 그림을 올리느라 멈추지 않는다.
                square.copy(Bitmap.Config.HARDWARE, false)?.also { square.recycle() } ?: square
            }
        // 줄인 그림이라고 알리면 Coil 은 칸보다 조금 작은 썸네일을 메모리에 두고도 쓰지 않는다.
        return ImageFetchResult(ready.asImage(), isSampled = false, dataSource = DataSource.DISK)
    }

    /**
     * 기기의 썸네일은 크기가 하나다. `loadThumbnail` 은 부탁한 크기에 긴 변을 맞춰 몇 분의 1 로 줄이므로 짧은 변이 칸에 모자란다.
     * 그래서 저장된 것을 바로 받아 칸에 맞춘다. 저장된 것이 칸보다 작으면 null.
     * 기기는 JPEG 로만 저장해 투명한 곳이 검어진다. 투명할 수 있는 형식도 null 이다.
     */
    private suspend fun systemThumbnail(): Bitmap? =
        coroutineScope {
            val signal = CancellationSignal()
            val size = Bundle().apply { putParcelable(ContentResolver.EXTRA_SIZE, Point(px, px)) }
            val source =
                ImageDecoder.createSource {
                    resolver.openTypedAssetFile(thumbnail.uri, "image/*", size, signal) ?: throw FileNotFoundException()
                }
            val result =
                async {
                    try {
                        square(source) { minOf(it.width, it.height) >= px && resolver.getType(thumbnail.uri) in OPAQUE_TYPES }.also {
                            if (!isActive) it.recycle()
                        }
                    } catch (_: IOException) {
                        null
                    }
                }
            try {
                result.await()
            } catch (e: CancellationException) {
                signal.cancel()
                throw e
            }
        }

    /** 가운데를 칸의 크기로 읽는다. 키우지는 않는다. [isUsable] 이 아니면 풀지 않고 IOException 을 던진다. */
    private fun square(
        source: ImageDecoder.Source,
        isUsable: (Size) -> Boolean = { true },
    ): Bitmap =
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val (width, height) = info.size.run { width to height }
            if (!isUsable(info.size)) throw IOException("쓸 수 없는 썸네일")
            val scale = minOf(1f, px.toFloat() / minOf(width, height), MAX_LONG_SIDE.toFloat() / maxOf(width, height))
            val side = (minOf(width, height) * scale).roundToInt().coerceAtLeast(1)
            // 양쪽에서 같은 만큼 잘라야 그림이 반 화소 밀리지 않는다.
            val cut = ((maxOf(width, height) * scale - side) / 2).roundToInt().coerceAtLeast(0)
            val (cutX, cutY) = if (width > height) cut to 0 else 0 to cut
            decoder.setTargetSize(side + cutX * 2, side + cutY * 2)
            decoder.crop = Rect(cutX, cutY, cutX + side, cutY + side)
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    /** [Options.context] 는 액티비티다. 읽는 동안 붙잡지 않게 [resolver] 를 따로 받는다. */
    class Factory(
        private val resolver: ContentResolver,
        private val cache: ThumbnailCache,
        private val dispatcher: CoroutineDispatcher,
    ) : Fetcher.Factory<Thumbnail> {
        override fun create(
            data: Thumbnail,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher = ThumbnailFetcher(data, resolver, cache, dispatcher)
    }

    private companion object {
        /** 파노라마처럼 긴 사진을 짧은 변에만 맞추면 통째로 메모리에 올라온다. */
        const val MAX_LONG_SIDE = 4096
        val OPAQUE_TYPES = setOf("image/jpeg", "image/heic", "image/heif")
    }
}
