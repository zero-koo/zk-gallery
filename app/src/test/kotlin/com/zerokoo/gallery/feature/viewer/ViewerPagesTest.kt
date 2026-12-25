package com.zerokoo.gallery.feature.viewer

import com.zerokoo.gallery.data.model.GridPhoto
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.ZoneOffset

class ViewerPagesTest {
    private fun pages(
        vararg ids: Long,
        current: Long,
        old: ViewerPages? = null,
    ) = ViewerPages.of(ZoneOffset.UTC, ids.map { GridPhoto(it, dateTakenUtc = 0L, dateModifiedUtc = 0L) }, current, old)

    private val ViewerPages.order get() = pages.map { if (it.photo == null) -it.id else it.id }

    @Test
    fun `the opened photo is found in the order of the grid`() {
        pages(5, 4, 3, 2, 1, current = 3).current shouldBe 2
    }

    @Test
    fun `new photos do not change the photo being seen`() {
        val now = pages(9, 8, 3, 2, 1, current = 2, old = pages(3, 2, 1, current = 2))
        now.pages[now.current].id shouldBe 2
    }

    @Test
    fun `a photo deleted while being seen leaves an empty page in its place`() {
        val old = pages(5, 4, 3, 2, 1, current = 3)
        pages(5, 4, 2, 1, current = 3, old = old).run {
            order shouldBe listOf(5L, 4L, -3L, 2L, 1L)
            current shouldBe 2
        }
        pages(5, 1, current = 3, old = old).order shouldBe listOf(5L, -3L, 1L)
        pages(5, 4, current = 3, old = old).order shouldBe listOf(5L, 4L, -3L)
        pages(current = 3, old = old).order shouldBe listOf(-3L)
    }

    @Test
    fun `the empty page stays while it is seen and leaves after that`() {
        val gone = pages(5, 4, 2, 1, current = 3, old = pages(5, 4, 3, 2, 1, current = 3))
        pages(5, 4, 2, 1, current = 3, old = gone).order shouldBe listOf(5L, 4L, -3L, 2L, 1L)
        pages(5, 4, 2, 1, current = 2, old = gone).order shouldBe listOf(5L, 4L, 2L, 1L)
    }
}
