package com.zerokoo.gallery.core.image

import android.graphics.Bitmap
import coil3.disk.DiskCache
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import okio.Buffer
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.ForwardingSink
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Sink
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.IOException

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThumbnailCacheTest {
    @get:Rule val folder = TemporaryFolder()

    private val bitmap = Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888)

    private fun cache(fileSystem: FileSystem = FileSystem.SYSTEM) =
        ThumbnailCache(
            DiskCache
                .Builder()
                .fileSystem(fileSystem)
                .directory(folder.root.toOkioPath())
                .maxSizeBytes(1_000_000L)
                .build(),
        )

    private fun full(sink: Sink) =
        object : ForwardingSink(sink) {
            override fun write(
                source: Buffer,
                byteCount: Long,
            ) = throw IOException("ENOSPC")
        }

    private suspend fun ThumbnailCache.tellsFailure() = withTimeoutOrNull(100L) { writeFailure.first() } != null

    @Test fun `썸네일 파일에 쓰지 못하면 알린다`() =
        runTest {
            val cache =
                cache(
                    object : ForwardingFileSystem(FileSystem.SYSTEM) {
                        override fun sink(
                            file: Path,
                            mustCreate: Boolean,
                        ) = super.sink(file, mustCreate).let { if ("journal" in file.name) it else full(it) }
                    },
                )
            cache.write("a", bitmap)
            cache.tellsFailure() shouldBe true
            cache.open("a") shouldBe null
        }

    @Test fun `캐시의 목록 파일에 쓰지 못해도 알린다`() =
        runTest {
            val cache =
                cache(
                    object : ForwardingFileSystem(FileSystem.SYSTEM) {
                        override fun appendingSink(
                            file: Path,
                            mustExist: Boolean,
                        ) = full(super.appendingSink(file, mustExist))
                    },
                )
            cache.write("a", bitmap)
            cache.tellsFailure() shouldBe true
        }

    @Test fun `다른 칸이 읽고 있는 썸네일을 다시 쓰는 것은 실패가 아니다`() =
        runTest {
            val cache = cache()
            cache.write("a", bitmap)
            cache.open("a")!!.use { cache.write("a", bitmap) }
            cache.tellsFailure() shouldBe false
        }
}
