package com.zerokoo.gallery.core.image

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.content.res.AssetFileDescriptor
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.compose.ui.unit.IntSize
import androidx.core.content.contentValuesOf
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.core.net.toUri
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
import coil3.toBitmap
import com.zerokoo.gallery.core.image.di.ImageModule
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.assertions.withClue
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
import java.io.File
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
        resolver: ContentResolver = context.contentResolver,
    ): ImageResult {
        val loader =
            ImageLoader
                .Builder(context)
                .memoryCache(null)
                .components { add(ThumbnailFetcher.Factory(resolver, cache, dispatcher)) }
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

    /** 가운데의 정사각형이 원본은 빨갛고 기기의 썸네일은 파랗다. 그 밖은 초록이다. */
    private inner class RedPhotoWithBlueThumbnail(
        private val thumbnail: IntSize,
    ) : ContentProvider() {
        override fun openTypedAssetFile(
            uri: Uri,
            mimeTypeFilter: String,
            opts: Bundle?,
            signal: CancellationSignal?,
        ): AssetFileDescriptor {
            val isThumbnail = opts?.containsKey(ContentResolver.EXTRA_SIZE) == true
            val size = if (isThumbnail) thumbnail else thumbnail * 4
            val file = File.createTempFile("photo", ".jpg", this@ThumbnailTest.context.cacheDir)
            val drawn = createBitmap(size.width, size.height).apply { eraseColor(Color.GREEN) }
            val side = minOf(size.width, size.height).toFloat()
            val left = (size.width - side) / 2
            val top = (size.height - side) / 2
            val paint = Paint().apply { color = if (isThumbnail) Color.BLUE else Color.RED }
            Canvas(drawn).drawRect(left, top, left + side, top + side, paint)
            file.outputStream().use { drawn.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            val opened = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            file.delete()
            return AssetFileDescriptor(opened, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
        }

        override fun onCreate() = true

        override fun getType(uri: Uri) = "image/jpeg"

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            selectionArgs: Array<String>?,
            sortOrder: String?,
        ) = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ) = null

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            selectionArgs: Array<String>?,
        ) = 0

        override fun delete(
            uri: Uri,
            selection: String?,
            selectionArgs: Array<String>?,
        ) = 0
    }

    @Test fun the_photo_is_read_only_when_the_devices_thumbnail_is_smaller_than_the_cell() =
        runBlocking<Unit> {
            // 폴드8 의 4:3 썸네일, 그것을 세운 것, 16:9, 짧은 변이 딱 맞는 것과 하나 모자란 것.
            val thumbnails = listOf(444 to 333, 333 to 444, 444 to 250, 444 to 192, 444 to 191)
            val read =
                thumbnails.map { (width, height) ->
                    val provider = RedPhotoWithBlueThumbnail(IntSize(width, height))
                    val uri = "content://photos/$width-$height".toUri()
                    val result = load(uri, ThumbnailSize.Small, cache(), resolver = ContentResolver.wrap(provider))
                    result.sides() shouldBe (192 to 192)
                    val square = (result as SuccessResult).image.toBitmap().copy(Bitmap.Config.ARGB_8888, false)
                    val corners = listOf(square[4, 4], square[187, 4], square[4, 187], square[187, 187])
                    withClue("$width x $height 의 가운데가 아니다") { corners.none { Color.green(it) > 128 } shouldBe true }
                    if (Color.blue(corners[0]) > Color.red(corners[0])) "thumbnail" else "photo"
                }
            read shouldBe listOf("thumbnail", "thumbnail", "thumbnail", "thumbnail", "photo")
        }

    /** 기기의 썸네일은 JPEG 라 투명한 곳이 검다. */
    @Test fun a_transparent_photo_stays_transparent_in_a_small_cell() =
        runBlocking<Unit> {
            val uri = insert(8, 8)
            val clear = createBitmap(1600, 1200)
            val file =
                context.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.DATA), null, null)!!.use { rows ->
                    rows.moveToFirst()
                    File(rows.getString(0))
                }
            file.outputStream().use { clear.compress(Bitmap.CompressFormat.PNG, 100, it) }
            context.contentResolver.update(uri, contentValuesOf(MediaStore.Images.Media.MIME_TYPE to "image/png"), null, null)

            val square = load(uri, ThumbnailSize.Small, cache()).shouldBeInstanceOf<SuccessResult>().image.toBitmap()

            Color.alpha(square.copy(Bitmap.Config.ARGB_8888, false)[96, 96]) shouldBe 0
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
