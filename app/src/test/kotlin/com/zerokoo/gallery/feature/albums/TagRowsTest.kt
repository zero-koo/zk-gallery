package com.zerokoo.gallery.feature.albums

import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagPath
import io.kotest.matchers.shouldBe
import org.junit.Test

class TagRowsTest {
    private val tags =
        listOf("a", "a/b", "a/b/c", "a/d", "e").mapIndexed { index, name -> Tag(index + 1L, TagPath(name), count = 1, cover = null) }

    private fun shown(vararg open: Long) = tags.rows(open.toSet()).map { "${"-".repeat(it.depth)}${it.tag.path.names.last()}" }

    @Test
    fun `only the opened levels are listed`() {
        shown() shouldBe listOf("a", "e")
        shown(1L) shouldBe listOf("a", "-b", "-d", "e")
        shown(1L, 2L) shouldBe listOf("a", "-b", "--c", "-d", "e")
        // 위가 접혀 있으면 아래를 펼쳤어도 보이지 않는다.
        shown(2L) shouldBe listOf("a", "e")
    }

    @Test
    fun `only tags with lower tags can be opened`() {
        tags.rows(setOf(1L, 2L)).filter { it.hasLower }.map { it.tag.path.text } shouldBe listOf("a", "a/b")
    }
}
