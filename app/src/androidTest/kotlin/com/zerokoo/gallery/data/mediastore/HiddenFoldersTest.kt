package com.zerokoo.gallery.data.mediastore

import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Environment
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * 설정 화면이 숨김 폴더를 볼 수 없다고 적은 근거다. 깨지면 안드로이드가 바뀐 것이니 화면의 글도 고친다.
 * 앱이 만든 사진은 권한이 없어도 보이므로, 보이지 않으면 권한 때문이 아니다.
 */
@RunWith(AndroidJUnit4::class)
class HiddenFoldersTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val name = "zk_${System.nanoTime()}"
    private val pictures = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
    private val shown = File(pictures, name)
    private val dotted = File(pictures, ".$name")
    private val noMedia = File(pictures, "${name}_nomedia")

    @After fun cleanup() = listOf(shown, dotted, noMedia).forEach { shell("rm -r $it") }

    private suspend fun visible() = source.queryRowsForSync()!!.map { it.mediaStoreId }.toSet()

    private fun addPhoto(folder: File) {
        folder.mkdirs()
        val photo = File(folder, "photo.jpg")
        photo.outputStream().use { createBitmap(16, 16).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        val scanned = CountDownLatch(1)
        MediaScannerConnection.scanFile(context, arrayOf(photo.path), null) { _, _ -> scanned.countDown() }
        check(scanned.await(10, TimeUnit.SECONDS)) { "${photo.path} 를 스캔하지 못했다" }
    }

    @Test fun photos_in_dotted_and_nomedia_folders_are_not_told_to_the_app() =
        runBlocking<Unit> {
            val before = visible()
            // 앱은 사진 폴더에 사진이 아닌 파일을 만들 수 없다.
            shell("mkdir $noMedia")
            shell("touch $noMedia/.nomedia")
            addPhoto(dotted)
            addPhoto(noMedia)
            visible() shouldBe before

            addPhoto(shown)
            (visible() - before).size shouldBe 1
        }
}
