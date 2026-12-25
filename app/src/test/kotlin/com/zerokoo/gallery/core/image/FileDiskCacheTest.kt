package com.zerokoo.gallery.core.image

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import okio.Path.Companion.toOkioPath
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileDiskCacheTest {
    @get:Rule val folder = TemporaryFolder()

    private fun cache(maxSize: Long = 1_000L) = FileDiskCache(folder.root.toOkioPath(), maxSize)

    private fun FileDiskCache.put(
        key: String,
        bytes: Int,
    ) = openEditor(key)!!.run {
        fileSystem.write(data) { write(ByteArray(bytes)) }
        commit()
    }

    private fun FileDiskCache.has(key: String) = openSnapshot(key) != null

    /** 파일의 때는 밀리초까지다. 쓰고 본 순서가 갈리게 모든 파일을 옛것으로 돌린다. */
    private fun anHourPasses() = folder.root.listFiles()!!.forEach { it.setLastModified(it.lastModified() - 3_600_000L) }

    @Test fun `앱을 다시 켜도 둔 것을 찾는다`() {
        cache().put("a", bytes = 10)

        val saved = cache().openSnapshot("a")!!

        saved.data.toFile().length() shouldBe 10L
        cache().openSnapshot("b") shouldBe null
    }

    @Test fun `가득 차면 본 지 오래된 것부터 지운다`() {
        val cache = cache(maxSize = 1_000L)
        cache.put("seen", bytes = 400)
        anHourPasses()
        cache.put("unseen", bytes = 400)
        anHourPasses()
        cache.has("seen") shouldBe true
        anHourPasses()

        cache.put("new", bytes = 400)

        listOf("seen", "unseen", "new").map { cache.has(it) } shouldBe listOf(true, false, true)
        cache.size shouldBe 800L
    }

    @Test fun `앞서 다른 것이 두고 간 파일도 크기에 넣고 오래되면 지운다`() {
        folder.newFile("journal").writeBytes(ByteArray(900))
        anHourPasses()

        val cache = cache(maxSize = 1_000L)
        cache.put("new", bytes = 400)

        folder.root.listFiles()!!.size shouldBe 1
        cache.has("new") shouldBe true
    }

    @Test fun `같은 것을 다시 쓰면 크기는 한 번만 센다`() {
        val cache = cache()
        cache.size shouldBe 0L
        cache.put("a", bytes = 300)
        cache.put("a", bytes = 200)

        cache.size shouldBe 200L
        cache.remove("a") shouldBe true
        cache.size shouldBe 0L
    }

    @Test fun `쓰는 동안에는 다른 이가 같은 것을 쓰지 못한다`() {
        val cache = cache()
        val editor = cache.openEditor("a")!!

        cache.openEditor("a") shouldBe null
        editor.abort()

        cache.openEditor("a") shouldNotBe null
    }

    @Test fun `쓰는 동안 비우면 쓰던 것도 남지 않는다`() {
        val cache = cache()
        val editor = cache.openEditor("a")!!
        cache.clear()
        cache.fileSystem.write(editor.data) { write(ByteArray(10)) }
        editor.commit()

        cache.has("a") shouldBe false
        folder.root.listFiles()!!.size shouldBe 0
    }

    @Test fun `비우기 전에 쓰던 것이 끝나도 새로 쓰는 것을 건드리지 않는다`() {
        val cache = cache()
        val before = cache.openEditor("a")!!
        cache.fileSystem.write(before.data) { write(ByteArray(10)) }
        cache.clear()
        val after = cache.openEditor("a")!!
        cache.fileSystem.write(after.data) { write(ByteArray(3)) }

        before.commit()
        cache.has("a") shouldBe false

        after.commit()
        cache
            .openSnapshot("a")!!
            .data
            .toFile()
            .length() shouldBe 3L
    }
}
