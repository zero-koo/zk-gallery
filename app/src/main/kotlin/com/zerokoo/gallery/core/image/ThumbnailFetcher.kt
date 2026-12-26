package com.zerokoo.gallery.core.image

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.media.ThumbnailUtils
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
import java.io.IOException
import kotlin.math.ceil

/**
 * 디스크에 둔 것, 기기가 만들어 둔 썸네일, 원본의 순서로 찾는다.
 * 기기의 썸네일은 화면 너비의 절반쯤이라 큰 칸에는 모자란다. 그때만 원본을 읽는다.
 * 만드는 동안 쓴 비트맵은 바로 놓는다. GC 에 맡기면 빠르게 넘기는 동안 썸네일 하나에 많으면 세 장씩 쌓인다.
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
                val square = squared(systemThumbnail()?.keepIfLargeEnough() ?: original())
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

    private suspend fun systemThumbnail(): Bitmap? =
        coroutineScope {
            val signal = CancellationSignal()
            val result =
                async {
                    try {
                        resolver.loadThumbnail(thumbnail.uri, Size(px, px), signal)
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

    /** 칸에 모자라면 놓고 null 을 준다. */
    private fun Bitmap.keepIfLargeEnough(): Bitmap? = if (minOf(width, height) >= px) this else null.also { recycle() }

    private fun original(): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, thumbnail.uri)) { decoder, info, _ ->
            val (width, height) = info.size.run { width to height }
            val scale = minOf(1f, px.toFloat() / minOf(width, height), MAX_LONG_SIDE.toFloat() / maxOf(width, height))
            decoder.setTargetSize(ceil(width * scale).toInt(), ceil(height * scale).toInt())
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }

    /** 받은 것은 놓는다. */
    private fun squared(bitmap: Bitmap): Bitmap {
        val side = minOf(px, bitmap.width, bitmap.height)
        return ThumbnailUtils.extractThumbnail(bitmap, side, side, ThumbnailUtils.OPTIONS_RECYCLE_INPUT)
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
    }
}
