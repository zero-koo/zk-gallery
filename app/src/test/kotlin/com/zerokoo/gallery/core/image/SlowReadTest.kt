package com.zerokoo.gallery.core.image

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import coil3.disk.DiskCache
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import okio.Path.Companion.toOkioPath
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.FileNotFoundException
import java.util.concurrent.CountDownLatch

/** 읽기를 기다리는 동안에는 화면이 닫혀도 액티비티가 메모리에 남는다. 접고 펴기를 되풀이하면 쌓인다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SlowReadTest {

    @get:Rule val folder = TemporaryFolder()

    private val uri = Uri.parse("content://slow/1")
    private val resolver = ApplicationProvider.getApplicationContext<Context>().contentResolver
    private val decoder = AndroidPhotoDecoder(resolver)

    @Before fun openSlowly() {
        started = CountDownLatch(1)
        finish = CountDownLatch(1)
        Robolectric.setupContentProvider(SlowProvider::class.java, "slow")
    }

    @After fun letItFinish() = finish.countDown()

    private fun stopsWaiting(read: suspend () -> Unit) = runBlocking<Unit> {
        val reading = launch(Dispatchers.IO) { read() }
        withTimeoutOrNull(10_000) { runInterruptible(Dispatchers.IO) { started.await() } } shouldNotBe null
        try {
            withTimeoutOrNull(2_000) { reading.cancelAndJoin() } shouldNotBe null
        } finally {
            finish.countDown()
        }
    }

    @Test fun `작은 그림을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.preview(uri) }

    @Test fun `사진을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.whole(uri, IntSize(10, 10)) }

    @Test fun `확대한 곳을 읽는 중에 그만두면 기다리지 않는다`() = stopsWaiting { decoder.parts(uri, emptyFlow()).collect { } }

    @Test fun `썸네일을 만드는 중에 그만두면 기다리지 않는다`() {
        val disk = DiskCache.Builder().directory(folder.root.toOkioPath()).maxSizeBytes(1_000_000L).build()
        stopsWaiting { ThumbnailFetcher(Thumbnail(uri, 0, ThumbnailSize.Small), resolver, ThumbnailCache(disk), Dispatchers.IO).fetch() }
    }

    class SlowProvider : ContentProvider() {
        private fun wait(): Nothing {
            started.countDown()
            finish.await()
            throw FileNotFoundException()
        }

        override fun openFile(uri: Uri, mode: String): ParcelFileDescriptor = wait()
        override fun openTypedAssetFile(uri: Uri, type: String, opts: Bundle?, signal: CancellationSignal?) = wait()
        override fun onCreate() = true
        override fun query(uri: Uri, columns: Array<String>?, where: String?, args: Array<String>?, order: String?) = null
        override fun getType(uri: Uri) = "image/jpeg"
        override fun insert(uri: Uri, values: ContentValues?) = null
        override fun delete(uri: Uri, where: String?, args: Array<String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<String>?) = 0
    }

    private companion object {
        lateinit var started: CountDownLatch
        lateinit var finish: CountDownLatch
    }
}
