package com.zerokoo.gallery.data.model

import io.kotest.matchers.shouldBe
import org.junit.Test
import java.text.Normalizer

class TagPathTest {
    private fun read(typed: String) = (TagPath.read(typed) as? TypedTag.Usable)?.path?.text

    @Test
    fun `a tag is read without its mark, extra slashes and extra blanks`() {
        read("#with/family") shouldBe "with/family"
        read("with/family") shouldBe "with/family"
        read(" # with / family ") shouldBe "with/family"
        read("/with//family/") shouldBe "with/family"
        read("제주\n 여행/첫째\u00A0날") shouldBe "제주 여행/첫째 날"
        read("제\u200B주") shouldBe "제주"
        read("👨‍👩‍👧/2026") shouldBe "👨‍👩‍👧/2026"
    }

    @Test
    fun `nothing to name is empty`() {
        listOf("", "  ", "#", "/", " # / / ").forEach { TagPath.read(it) shouldBe TypedTag.Empty }
    }

    @Test
    fun `a mark is only allowed at the front`() {
        listOf("#a #b", "a#b", "with/#family").forEach { TagPath.read(it) shouldBe TypedTag.MarkInside }
    }

    @Test
    fun `the length is counted in characters of the whole name`() {
        read("가".repeat(100)) shouldBe "가".repeat(100)
        TagPath.read("가".repeat(101)) shouldBe TypedTag.TooLong
        TagPath.read("가".repeat(50) + "/" + "나".repeat(50)) shouldBe TypedTag.TooLong
        read("🌊".repeat(100)) shouldBe "🌊".repeat(100)
    }

    @Test
    fun `letter case and split Hangul do not make another tag`() {
        TagPath("With/Family").key shouldBe TagPath("with/family").key
        val split = Normalizer.normalize("가족/제주", Normalizer.Form.NFD)
        (split == "가족/제주") shouldBe false
        read(split) shouldBe "가족/제주"
    }

    @Test
    fun `only whole names count as being under a tag`() {
        TagPath("with/family").isUnder(TagPath("With")) shouldBe true
        TagPath("with/family/2026").isUnder(TagPath("with")) shouldBe true
        TagPath("without").isUnder(TagPath("with")) shouldBe false
        TagPath("with").isUnder(TagPath("with")) shouldBe false
        TagPath("with").isUnder(TagPath("with/family")) shouldBe false
    }

    @Test
    fun `lower tags follow their upper tag even when another name sorts between them`() {
        listOf("with", "with friends", "with/family", "with/art", "without", "가족", "with/family/2026")
            .map(::TagPath)
            .sortedWith(tagOrder())
            .map { it.text }
            .filter { it.startsWith("with", ignoreCase = true) } shouldBe
            listOf("with", "with/art", "with/family", "with/family/2026", "with friends", "without")
    }

    /** 터키어의 ı 와 i 는 대소문자를 가리지 않고 견주면 같지만 다른 태그다. */
    @Test
    fun `letters that only look alike in upper case do not mix up the levels`() {
        val sorted = listOf("kır/b", "kir/a", "kis", "kır", "kir").map(::TagPath).sortedWith(tagOrder())
        listOf("kır/b", "kir/a").map(::TagPath).forEach { lower -> sorted[sorted.indexOf(lower) - 1] shouldBe lower.parent }
    }

    @Test
    fun `searching ignores the slashes that naming ignores`() {
        TagPath.searchKey("#With/") shouldBe "with"
        TagPath.searchKey("/with//Family/") shouldBe "with/family"
        TagPath.searchKey(" # ") shouldBe ""
    }
}
