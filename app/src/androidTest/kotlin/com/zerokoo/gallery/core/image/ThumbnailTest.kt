package com.zerokoo.gallery.core.image

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.size.Precision
import coil3.size.Scale
import com.zerokoo.gallery.core.image.di.ImageModule
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Sink
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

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
        val disk =
            DiskCache
                .Builder()
                .directory(directory)
                .fileSystem(fileSystem)
                .maxSizeBytes(10_000_000L)
                .build()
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
    ): ImageResult {
        val loader =
            ImageLoader
                .Builder(context)
                .memoryCache(null)
                .components { add(ThumbnailFetcher.Factory(context.contentResolver, cache, Dispatchers.IO)) }
                .build()
        return loader.execute(ImageRequest.Builder(context).data(Thumbnail(uri, modifiedUtc = 1L, size)).build())
    }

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

    @Test fun a_full_disk_still_shows_photos_and_is_told_once() =
        runBlocking<Unit> {
            val cache = cache(fullDisk)
            load(insert(1600, 1200), ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            withTimeout(5_000L) { cache.writeFailure.first() }

            load(insert(1600, 1200), ThumbnailSize.Medium, cache).shouldBeInstanceOf<SuccessResult>()
            withTimeoutOrNull(500L) { cache.writeFailure.first() } shouldBe null
        }
}
