package com.zerokoo.gallery.core.image

import android.net.Uri
import android.os.Debug
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.EventListener
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.Options
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.zerokoo.gallery.core.image.di.ImageModule
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Sink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.util.concurrent.Executors

@RunWith(AndroidJUnit4::class)
class ThumbnailTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory = context.cacheDir.resolve("thumbnails-${System.nanoTime()}")
    private val disks = mutableListOf<DiskCache>()
    private val inserted = mutableListOf<Uri>()

    private val fullDisk =
        object : ForwardingFileSystem(FileSystem.SYSTEM) {
            override fun sink(
                file: Path,
                mustCreate: Boolean,
            ): Sink = throw IOException("ENOSPC")
        }

    private fun cache(fileSystem: FileSystem = FileSystem.SYSTEM): ThumbnailCache {
        val disk = FileDiskCache(directory.toOkioPath(), maxSize = 10_000_000L, fileSystem)
        disks += disk
        return ThumbnailCache(disk)
    }

    @After fun cleanup() {
        // 닫지 않은 파일이 있으면 StrictMode 가 테스트 프로세스를 끝낸다.
        disks.forEach { it.shutdown() }
        inserted.forEach { runCatching { MediaStoreTestHelper.delete(it) } }
        directory.deleteRecursively()
    }

    private fun insert(
        width: Int,
        height: Int,
    ) = MediaStoreTestHelper.insertTestJpeg(width = width, height = height).also { inserted += it }

    private suspend fun load(
        uri: Uri,
        size: ThumbnailSize,
        cache: ThumbnailCache,
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
    ): ImageResult {
        val loader =
            ImageLoader
                .Builder(context)
                .memoryCache(null)
                .components { add(ThumbnailFetcher.Factory(context.contentResolver, cache, dispatcher)) }
                .build()
        return loader.execute(ImageRequest.Builder(context).data(Thumbnail(uri, modifiedUtc = 1L, size)).build())
    }

    private fun requestOf(uri: Uri) = ImageRequest.Builder(context).data(Thumbnail(uri, modifiedUtc = 1L, ThumbnailSize.Medium)).build()

    private fun ImageResult.sides() = shouldBeInstanceOf<SuccessResult>().image.let { it.width to it.height }

    @Test fun photos_of_any_shape_become_squares_as_big_as_asked() =
        runBlocking<Unit> {
            val cache = cache()
            for ((width, height) in listOf(1600 to 1200, 1200 to 1600, 1080 to 2340, 6000 to 1200)) {
                val uri = insert(width, height)
                for (size in listOf(ThumbnailSize.Small, ThumbnailSize.Medium, ThumbnailSize.Large)) {
                    load(uri, size, cache).sides() shouldBe (size.px to size.px)
                }
            }
        }

    @Test fun a_small_photo_is_not_enlarged() =
        runBlocking<Unit> {
            load(insert(100, 300), ThumbnailSize.Medium, cache()).sides() shouldBe (100 to 100)
        }

    /**
     * 자바 힙에서는 비트맵이 아주 작아, 놓지 않으면 GC 가 늦게 와서 넘기는 동안 수십 MB 가 쌓인다.
     * 한 스레드에서 만든다. 에뮬레이터는 하드웨어 비트맵을 처음 만드는 스레드마다 4.6MB 를 잡고 놓지 않아, 스레드가 바뀌면 섞인다.
     */
    @Test fun making_thumbnails_leaves_no_bitmaps_waiting_for_gc() =
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { oneThread ->
            runBlocking<Unit> {
                val cache = cache()
                val photos = List(12) { insert(1600, 1200) }
                load(photos.first(), ThumbnailSize.Large, cache, oneThread).shouldBeInstanceOf<SuccessResult>()
                val before = Debug.getNativeHeapAllocatedSize()

                photos.drop(1).forEach { load(it, ThumbnailSize.Large, cache, oneThread).sides() shouldBe (768 to 768) }

                val oneThumbnail = 768L * 768 * 4
                Debug.getNativeHeapAllocatedSize() - before shouldBeLessThan 3 * oneThumbnail
            }
        }

    @Test fun a_thumbnail_on_disk_is_used_without_reading_the_photo_again() =
        runBlocking<Unit> {
            val uri = insert(1600, 1200)
            val cache = cache()
            load(uri, ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            MediaStoreTestHelper.delete(uri)

            load(uri, ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            load(uri, ThumbnailSize.Large, cache).shouldBeInstanceOf<ErrorResult>()
        }

    @Test fun a_thumbnail_a_little_smaller_than_its_cell_is_used_from_memory() =
        runBlocking<Unit> {
            val uri = insert(1600, 1200)
            val thumbnails = cache()
            val loader = ImageModule.provideImageLoader(context, disks.last(), thumbnails)
            val request =
                ImageRequest
                    .Builder(context)
                    .data(Thumbnail(uri, modifiedUtc = 1L, ThumbnailSize.Medium))
                    .size(420)
                    .scale(Scale.FILL)
                    .precision(Precision.INEXACT)
                    .build()

            val sources = List(2) { loader.execute(request).shouldBeInstanceOf<SuccessResult>().dataSource }

            sources.last() shouldBe DataSource.MEMORY_CACHE
        }

    @Test fun a_broken_thumbnail_on_disk_is_made_again() =
        runBlocking<Unit> {
            val thumbnails = cache()
            val loader = ImageModule.provideImageLoader(context, disks.last(), thumbnails)
            val request = requestOf(insert(1600, 1200))
            loader.execute(request).shouldBeInstanceOf<SuccessResult>()

            val file = directory.listFiles()!!.single()
            val whole = file.readBytes()
            val end = whole.copyOfRange(whole.size - 8, whole.size)
            // 비었거나, 0 으로 찼거나, 잘렸거나, 뒤쪽만 0 이거나, 끝은 맞는데 그림이 아닌 것.
            val broken =
                listOf(
                    ByteArray(0),
                    ByteArray(4_096),
                    whole.copyOf(whole.size / 2),
                    whole.copyOf(whole.size / 2).copyOf(whole.size),
                    ByteArray(4_096) + end,
                )
            for (bytes in broken) {
                file.writeBytes(bytes)
                loader.memoryCache!!.clear()
                loader.execute(request).sides() shouldBe (384 to 384)
                file.readBytes() shouldBe whole
            }
        }

    @Test fun a_thumbnail_with_transparency_is_read_back_from_disk() =
        runBlocking<Unit> {
            val cache = cache()
            val uri = insert(1600, 1200)
            val key = Thumbnail(uri, modifiedUtc = 1L, ThumbnailSize.Medium).key
            cache.write(key, createBitmap(384, 384).apply { eraseColor(0x400000FF) })
            MediaStoreTestHelper.delete(uri)
            load(uri, ThumbnailSize.Medium, cache).sides() shouldBe (384 to 384)
        }

    @Test fun a_thumbnail_removed_while_it_is_opened_is_made_again() =
        runBlocking<Unit> {
            val thumbnails = cache()
            var removals = 0
            val removeOnce =
                object : EventListener() {
                    override fun fetchEnd(
                        request: ImageRequest,
                        fetcher: Fetcher,
                        options: Options,
                        result: FetchResult?,
                    ) {
                        if (removals++ == 0) directory.listFiles()!!.single().delete()
                    }
                }
            val loader = ImageModule.provideImageLoader(context, disks.last(), thumbnails)
            val request = requestOf(insert(1600, 1200))
            loader.execute(request).shouldBeInstanceOf<SuccessResult>()
            loader.memoryCache!!.clear()

            val removing = loader.newBuilder().eventListener(removeOnce).build()
            removing.execute(request).sides() shouldBe (384 to 384)
            removals shouldBe 2
        }

    @Test fun a_full_disk_still_shows_photos_and_is_told_once() =
        runBlocking<Unit> {
            val cache = cache(fullDisk)
            load(insert(1600, 1200), ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            withTimeout(5_000L) { cache.writeFailure.first() }

            load(insert(1600, 1200), ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            withTimeoutOrNull(500L) { cache.writeFailure.first() } shouldBe null
        }
}
