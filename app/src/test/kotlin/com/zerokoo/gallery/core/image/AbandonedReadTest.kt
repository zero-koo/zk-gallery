package com.zerokoo.gallery.core.image

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapRegionDecoder
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import coil3.fetch.ImageFetchResult
import coil3.toBitmap
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.Implementation
import org.robolectric.annotation.Implements
import org.robolectric.shadow.api.Shadow
import org.robolectric.util.ReflectionHelpers
import java.io.File
import java.io.FileDescriptor
import java.io.IOException
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.CountDownLatch
import kotlin.coroutines.CoroutineContext
import kotlin.time.Duration.Companion.seconds
import android.graphics.Rect as PixelRect

/** 읽던 사진을 두고 화면을 떠나면 아무도 받지 않은 그림은 GC 를 기다리지 않고 바로 놓는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], shadows = [FakeImageDecoder::class, FakeRegionDecoder::class])
@GraphicsMode(GraphicsMode.Mode.NATIVE) // 아니면 안드로이드가 그림을 세지 않는다.
class AbandonedReadTest {
    @get:Rule val folder = TemporaryFolder()

    private val uri = "content://${MediaStore.AUTHORITY}/1".toUri()
    private val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
    private val decoder = AndroidPhotoDecoder(resolver)
    private val main = shadowOf(Looper.getMainLooper())
    private val visible = MutableStateFlow(VisiblePart(Rect(0f, 0f, 1f, 1f), IntSize(SIDE, SIDE)))

    private val before = allBitmaps()

    @Before fun startOver() {
        Decoded.reset()
        Robolectric.setupContentProvider(FileProvider::class.java, MediaStore.AUTHORITY)
    }

    @After fun letItFinish() = Decoded.finish.countDown()

    private suspend fun seeParts() = decoder.parts(uri, visible).collect { }

    private fun fetcher(
        dispatcher: CoroutineDispatcher = Dispatchers.IO,
        files: FileSystem = FileSystem.SYSTEM,
    ): ThumbnailFetcher {
        val disk = FileDiskCache(folder.newFolder().toOkioPath(), maxSize = 1_000_000L, files)
        return ThumbnailFetcher(Thumbnail(uri, 0, ThumbnailSize.Small), resolver, ThumbnailCache(disk), dispatcher)
    }

    private fun leaveWhileDecoding(read: suspend () -> Unit) {
        Decoded.finish = CountDownLatch(1)
        leaveBetween(Decoded.started, Decoded.finish, read)
    }

    /** [started] 가 되면 떠나고, 그 뒤에 [finish] 를 풀어 하던 일을 마저 하게 한다. */
    private fun leaveBetween(
        started: CountDownLatch,
        finish: CountDownLatch,
        read: suspend () -> Unit,
    ) {
        val reading = CoroutineScope(Dispatchers.Main).launch { read() }
        main.idle()
        waitUntil { started.count == 0L }
        reading.cancel()
        main.idle()
        finish.countDown()
        everythingIsLetGo(count = 1)
    }

    /** 다 읽은 것이 메인 스레드의 차례를 기다리는 사이에 떠난다. */
    private fun leaveBeforeMainTakesIt(
        count: Int = 1,
        read: suspend () -> Unit,
    ) {
        Decoded.finish = CountDownLatch(1)
        val reading = CoroutineScope(Dispatchers.Main).launch { read() }
        // 메인 스레드가 할 일을 마친 뒤에 풀어야 풀린 것이 다음 차례를 기다린다.
        main.idle()
        Decoded.finish.countDown()
        waitUntil { !main.isIdle }
        for (more in 2..count) {
            visible.value = VisiblePart(Rect(0f, 0f, 1f / more, 1f), IntSize(SIDE, SIDE))
            waitUntil { Decoded.bitmaps.size == more }
        }
        reading.cancel()
        main.idle()
        everythingIsLetGo(count)
    }

    /** [count] 장을 풀었고, 옮긴 것까지 남은 그림이 없다. */
    private fun everythingIsLetGo(count: Int) =
        runBlocking {
            eventually(5.seconds) {
                Decoded.bitmaps.size shouldBe count
                left() shouldBe emptyList()
            }
        }

    /** 안드로이드가 세어 두는 이 프로세스의 그림에서 읽는 동안 생기고 놓지 않은 것. */
    private fun left() = allBitmaps().filterNot { it.isRecycled } - before

    private fun allBitmaps() =
        synchronized(Bitmap::class.java) {
            ReflectionHelpers.getStaticField<Map<Bitmap, *>>(Bitmap::class.java, "sAllBitmaps").keys.toSet()
        }

    private fun waitUntil(condition: () -> Boolean) = runBlocking { eventually(5.seconds) { condition() shouldBe true } }

    @Test fun `작은 그림을 푸는 중에 떠난다`() = leaveWhileDecoding { decoder.preview(uri) }

    @Test fun `사진을 푸는 중에 떠난다`() = leaveWhileDecoding { decoder.whole(uri, IntSize(SIDE, SIDE)) }

    @Test fun `확대한 곳을 푸는 중에 떠난다`() = leaveWhileDecoding { seeParts() }

    @Test fun `작은 그림을 받기 전에 떠난다`() = leaveBeforeMainTakesIt { decoder.preview(uri) }

    @Test fun `사진을 받기 전에 떠난다`() = leaveBeforeMainTakesIt { decoder.whole(uri, IntSize(SIDE, SIDE)) }

    @Test fun `확대한 곳을 받기 전에 떠난다`() = leaveBeforeMainTakesIt { seeParts() }

    @Test fun `확대한 곳이 여럿 쌓인 채 떠난다`() = leaveBeforeMainTakesIt(count = 3) { seeParts() }

    @Test fun `썸네일을 푸는 중에 떠난다`() = leaveWhileDecoding { fetcher().fetch() }

    @Test fun `기기의 썸네일을 쓸 수 없어 원본을 푸는 중에 떠난다`() {
        Decoded.unusable = 1
        leaveWhileDecoding { fetcher().fetch() }
    }

    @Test fun `썸네일을 받기 전에 떠난다`() = leaveBeforeMainTakesIt { fetcher().fetch() }

    @Test fun `썸네일을 디스크에 쓰는 중에 떠난다`() {
        val writing = CountDownLatch(1)
        val finish = CountDownLatch(1)
        val slow =
            object : ForwardingFileSystem(FileSystem.SYSTEM) {
                override fun sink(
                    file: Path,
                    mustCreate: Boolean,
                ) = super.sink(file, mustCreate).also {
                    writing.countDown()
                    finish.await()
                }
            }
        leaveBetween(writing, finish) { fetcher(files = slow).fetch() }
    }

    @Test fun `썸네일을 만드는 어느 단계의 사이에 떠나도 놓는다`() {
        var steps = 0
        do {
            Decoded.reset()
            val making = StepByStep()
            val reading = CoroutineScope(Dispatchers.Main).launch { fetcher(making).fetch() }
            main.idle()
            repeat(steps) { making.step() }
            val hasMore = making.hasMore
            reading.cancel()
            main.idle()
            while (making.step()) main.idle()
            withClue("${steps}단계 뒤에 떠남") { left() shouldBe emptyList() }
            steps++
        } while (hasMore)
        Decoded.bitmaps.size shouldBe 1
    }

    /** 디스크에 쓰지 못하면 [ThumbnailCache] 가 처리하고 던지지 않는다. */
    @Test fun `썸네일을 디스크에 쓰지 못해도 쓰던 그림을 놓는다`() {
        val full =
            object : ForwardingFileSystem(FileSystem.SYSTEM) {
                override fun sink(
                    file: Path,
                    mustCreate: Boolean,
                ) = throw IOException("ENOSPC")
            }
        val shown = runBlocking { fetcher(files = full).fetch() as ImageFetchResult }.image.toBitmap()
        left() shouldBe listOf(shown)
    }

    /** 맡은 일을 한 단계씩만 한다. */
    private class StepByStep : CoroutineDispatcher() {
        private val tasks = ArrayDeque<Runnable>()
        val hasMore get() = tasks.isNotEmpty()

        override fun dispatch(
            context: CoroutineContext,
            block: Runnable,
        ) {
            tasks += block
        }

        /** 할 일이 없으면 false. */
        fun step(): Boolean {
            val task = tasks.removeFirstOrNull() ?: return false
            task.run()
            return true
        }
    }

    class FileProvider : ContentProvider() {
        private val file = File.createTempFile("photo", null).apply { deleteOnExit() }

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)

        override fun openTypedAssetFile(
            uri: Uri,
            type: String,
            opts: Bundle?,
            signal: CancellationSignal?,
        ) = openAssetFile(uri, "r")

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            columns: Array<String>?,
            where: String?,
            args: Array<String>?,
            order: String?,
        ) = null

        override fun getType(uri: Uri) = "image/jpeg"

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ) = null

        override fun delete(
            uri: Uri,
            where: String?,
            args: Array<String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            where: String?,
            args: Array<String>?,
        ) = 0
    }
}

private const val SIDE = 10

/** 흉내 낸 디코더가 푼 그림 모두. */
private object Decoded {
    val bitmaps = CopyOnWriteArrayList<Bitmap>()
    var started = CountDownLatch(1)
    var finish = CountDownLatch(0)

    /** 앞의 이만큼은 쓸 수 없는 그림이라 풀지 않는다. */
    var unusable = 0

    fun reset() {
        unusable = 0
        bitmaps.clear()
        started = CountDownLatch(1)
        finish = CountDownLatch(0)
    }

    fun decode(): Bitmap {
        if (unusable-- > 0) throw IOException("쓸 수 없는 그림")
        started.countDown()
        finish.await()
        return createBitmap(SIDE, SIDE).also { bitmaps += it }
    }
}

@Suppress("UtilityClassWithPublicConstructor") // Robolectric 은 클래스로 된 것만 받는다.
@Implements(ImageDecoder::class)
class FakeImageDecoder {
    companion object {
        @Suppress("UnusedParameter") // 안드로이드의 것과 모양이 같아야 대신한다.
        @JvmStatic
        @Implementation
        fun decodeBitmap(
            source: ImageDecoder.Source,
            listener: ImageDecoder.OnHeaderDecodedListener,
        ): Bitmap = Decoded.decode()
    }
}

@Implements(BitmapRegionDecoder::class)
class FakeRegionDecoder {
    @Implementation fun getWidth() = SIDE

    @Implementation fun getHeight() = SIDE

    @Implementation
    fun recycle() {
        // 흉내 낸 것이라 닫을 것이 없다.
    }

    @Suppress("UnusedParameter") // 안드로이드의 것과 모양이 같아야 대신한다.
    @Implementation
    fun decodeRegion(
        area: PixelRect,
        options: BitmapFactory.Options?,
    ): Bitmap = Decoded.decode()

    companion object {
        @Suppress("UnusedParameter") // 안드로이드의 것과 모양이 같아야 대신한다.
        @JvmStatic
        @Implementation
        fun newInstance(
            file: FileDescriptor,
            isShareable: Boolean,
        ): BitmapRegionDecoder = Shadow.newInstanceOf(BitmapRegionDecoder::class.java)
    }
}
