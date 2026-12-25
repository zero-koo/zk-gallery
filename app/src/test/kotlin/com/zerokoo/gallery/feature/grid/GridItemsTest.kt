package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.support.photosByMonth
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.YearMonth

class GridItemsTest {
    private val may = YearMonth.of(2026, 5)
    private val june = YearMonth.of(2026, 6)

    /** 자리: 0 유월, 1~3 사진 5 4 3, 4 오월, 5~6 사진 2 1. */
    private val items = GridItems(photosByMonth(june to 3, may to 2))

    private fun PhotosByMonth.without(vararg ids: Long) =
        copy(
            months = months.map { m -> m.copy(photos = m.photos.filter { it.mediaStoreId !in ids }) }.filter { it.photos.isNotEmpty() },
        )

    @Test fun `머리글까지 센 자리에서 사진과 달을 찾는다`() {
        items.size shouldBe 7
        items.photoCount shouldBe 5
        (0..6).map { items.photoAt(it)?.mediaStoreId } shouldBe listOf(null, 5L, 4L, 3L, null, 2L, 1L)
        (0..6).map { items.monthOf(it) } shouldBe listOf(0, 0, 0, 0, 1, 1, 1)
        items.itemOf(2L) shouldBe 5
        items.itemOf(99L) shouldBe null
    }

    @Test fun `보던 사진이 없어지면 그 뒤의, 뒤에도 없으면 앞의 가장 가까운 사진이다`() {
        val now = GridItems(items.photos.without(3L))
        now.placeOf(items, 3) shouldBe now.itemOf(2L)

        val end = GridItems(items.photos.without(1L, 2L))
        end.placeOf(items, 5) shouldBe end.itemOf(3L)

        GridItems(photosByMonth()).placeOf(items, 5) shouldBe null
    }

    @Test fun `머리글이 없으면 사진만 센다`() {
        val day = GridItems(photosByMonth(june to 3), hasHeaders = false)

        day.size shouldBe 3
        day.photoCount shouldBe 3
        (0..2).map { day.photoAt(it)?.mediaStoreId } shouldBe listOf(3L, 2L, 1L)
        day.itemOf(3L) shouldBe 0
    }
}
