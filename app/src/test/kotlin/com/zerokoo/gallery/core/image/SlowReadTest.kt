package com.zerokoo.gallery.core.image

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.res.AssetFileDescriptor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import androidx.compose.ui.unit.IntSize
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import coil3.disk.DiskCache
import com.zerokoo.gallery.core.image.di.ImageModule
import io.kotest.assertions.nondeterministic.continually
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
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
import java.io.FileNotFoundException
import java.util.concurrent.CountDownLatch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** 읽기를 기다리는 동안에는 화면이 닫혀도 액티비티가 메모리에 남는다. 접고 펴기를 되풀이하면 쌓인다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SlowReadTest {
    @get:Rule val folder = TemporaryFolder()

    private val uri = "content://${MediaStore.AUTHORITY}/1".toUri()
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val decoder = AndroidPhotoDecoder(context.contentResolver)

    @Before fun openSlowly() {
        finish = CountDownLatch(1)
        Robolectric.setupContentProvider(SlowProvider::class.java, MediaStore.AUTHORITY)
    }

    @After fun letItFinish() = finish.countDown()

    /** [read] 를 [times] 개 한꺼번에 시작하고, 모두 막혀 있을 때 그만둔다. */
    private fun stopsWaiting(
        times: Int = 1,
        read: suspend () -> Unit,
    ) {
        started = CountDownLatch(times)
        val scope = CoroutineScope(Dispatchers.IO)
        val reading = scope.launch { repeat(times) { launch { read() } } }
        waitUntil { started.count == 0L }
        reading.cancel()
        try {
            waitUntil { reading.isCompleted }
        } finally {
            finish.countDown()
        }
    }

    /** Coil 은 메인 스레드에서도 일한다. */
    private fun waitUntil(condition: () -> Boolean) =
        runBlocking {
            eventually(5.seconds) {
                shadowOf(Looper.getMainLooper()).idle()
                condition() shouldBe true
            }
        }

    @Test fun `작은 그림을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.preview(uri) }

    @Test fun `사진을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.whole(uri, IntSize(10, 10)) }

    @Test fun `확대한 곳을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.parts(uri, emptyFlow()).collect { } }

    @Test fun `한꺼번에 읽을 수 있는 만큼 썸네일을 만드는 중에 그만두어도 기다리지 않는다`() {
        val disk =
            DiskCache
                .Builder()
                .directory(folder.root.toOkioPath())
                .maxSizeBytes(1_000_000L)
                .build()
        val loader = ImageModule.provideImageLoader(context, disk, ThumbnailCache(disk))
        val request = thumbnailRequest(context, loader, Thumbnail(uri, 0, ThumbnailSize.Small))
        stopsWaiting(times = 6) { loader.execute(request) }
    }

    /** 알리지 않으면 지나간 칸의 썸네일을 기기가 끝까지 만드느라, 멈춘 자리의 칸이 늦게 나온다. */
    @Test fun `썸네일을 만드는 중에 그만두면 기기에도 그만두라고 한다`() {
        val cache = ThumbnailCache(FileDiskCache(folder.root.toOkioPath(), maxSize = 1_000_000L))
        val fetcher = ThumbnailFetcher(Thumbnail(uri, 0, ThumbnailSize.Small), context.contentResolver, cache, Dispatchers.IO)
        toldToStop = CountDownLatch(1)
        stopsWaiting { fetcher.fetch() }
        waitUntil { toldToStop.count == 0L }
    }

    /** 넘길 때 세 장을 한꺼번에 풀면 메모리가 그만큼 겹친다. */
    @Test fun `사진은 한 번에 한 장만 읽는다`() {
        started = CountDownLatch(2)
        val scope = CoroutineScope(Dispatchers.IO)

        @Suppress("SuspendFunSwallowedCancellation") // 읽은 결과가 아니라 함께 읽는 수만 본다.
        val reading = scope.launch { repeat(2) { launch { runCatching { decoder.whole(uri, IntSize(10, 10)) } } } }
        try {
            waitUntil { started.count == 1L }
            runBlocking { continually(300.milliseconds) { started.count shouldBe 1L } }
        } finally {
            finish.countDown()
        }
        waitUntil { reading.isCompleted }
        started.count shouldBe 0L
    }

    class SlowProvider : ContentProvider() {
        private fun wait(): Nothing {
            started.countDown()
            finish.await()
            throw FileNotFoundException()
        }

        override fun openFile(
            uri: Uri,
            mode: String,
        ): ParcelFileDescriptor = wait()

        override fun openTypedAssetFile(
            uri: Uri,
            type: String,
            opts: Bundle?,
            signal: CancellationSignal?,
        ): AssetFileDescriptor {
            signal?.setOnCancelListener { toldToStop.countDown() }
            wait()
        }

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

    private companion object {
        lateinit var started: CountDownLatch
        lateinit var finish: CountDownLatch
        var toldToStop = CountDownLatch(1)
    }
}
