package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.data.model.filter
import com.zerokoo.gallery.support.photosByDay
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class GridItemsTest {
    /** 자리: 0~2 28일의 사진 5 4 3, 3 틈, 4~5 27일의 사진 2 1, 6 틈. */
    private val items = GridItems(photosByDay(YearMonth.of(2026, 6) to 5, perDay = 3))

    @Test fun `틈까지 센 자리에서 사진과 날을 찾는다`() {
        items.size shouldBe 7
        items.photoCount shouldBe 5
        (0..6).map { items.photoAt(it)?.mediaStoreId } shouldBe listOf(5L, 4L, 3L, null, 2L, 1L, null)
        (0..6).map { items.dayOf(it) } shouldBe listOf(0, 0, 0, 0, 1, 1, 1)
        items.dateOf(3) shouldBe LocalDate.of(2026, 6, 28)
        items.itemOf(2L) shouldBe 4
        items.itemOf(99L) shouldBe null
    }

    @Test fun `보던 사진이 없어지면 그 뒤의, 뒤에도 없으면 앞의 가장 가까운 사진이다`() {
        fun without(vararg ids: Long) = GridItems(items.photos.filter { it.mediaStoreId !in ids })

        without(3L).let { it.placeOf(items, 2) shouldBe it.itemOf(2L) }
        without(1L, 2L).let { it.placeOf(items, 4) shouldBe it.itemOf(3L) }
        GridItems(photosByDay()).placeOf(items, 4) shouldBe null
    }
}
