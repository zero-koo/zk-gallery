package com.zerokoo.gallery.core.image

import androidx.core.graphics.createBitmap
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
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

    private val bitmap = createBitmap(4, 4)

    private fun cache(fileSystem: FileSystem = FileSystem.SYSTEM) =
        ThumbnailCache(FileDiskCache(folder.root.toOkioPath(), maxSize = 1_000_000L, fileSystem))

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
                        ) = full(super.sink(file, mustCreate))
                    },
                )
            cache.write("a", bitmap)
            cache.tellsFailure() shouldBe true
            cache.open("a") shouldBe null
        }

    @Test fun `썸네일을 둘 폴더를 만들지 못해도 알린다`() =
        runTest {
            val cache =
                cache(
                    object : ForwardingFileSystem(FileSystem.SYSTEM) {
                        override fun createDirectory(
                            dir: Path,
                            mustCreate: Boolean,
                        ) = throw IOException("ENOSPC")
                    },
                )
            folder.root.delete()
            cache.write("a", bitmap)
            cache.tellsFailure() shouldBe true
        }

    @Test fun `다 적히지 않은 썸네일은 지우고 없는 것으로 친다`() {
        val cache = cache()
        cache.write("a", bitmap)
        val file = folder.root.listFiles()!!.single()
        val whole = file.readBytes()

        val halfZeros = whole.copyOf(whole.size / 2).copyOf(whole.size)
        for (broken in listOf(ByteArray(0), whole.copyOf(3), whole.copyOf(whole.size - 1), halfZeros)) {
            file.writeBytes(broken)
            cache.open("a") shouldBe null
            file.exists() shouldBe false
        }

        cache.write("a", bitmap)
        cache.open("a") shouldNotBe null
    }

    @Test fun `다른 칸이 읽고 있는 썸네일을 다시 쓰는 것은 실패가 아니다`() =
        runTest {
            val cache = cache()
            cache.write("a", bitmap)
            cache.open("a")!!.use { cache.write("a", bitmap) }
            cache.tellsFailure() shouldBe false
        }
}
