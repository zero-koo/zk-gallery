package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.support.photosByMonth
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.YearMonth

class GridHeightsTest {

    private val items = GridItems(photosByMonth(YearMonth.of(2026, 3) to 7, YearMonth.of(2026, 2) to 3, YearMonth.of(2026, 1) to 100))

    /** 세 열이면 칸은 100, 줄은 102, 머리글은 52 다. */
    private val heights = GridHeights(items, columns = 3, GridMeasure(viewport = 500, width = 304, header = 50, gap = 2))

    @Test fun `달마다 머리글과 줄의 높이를 더한다`() {
        heights.heightOf(item = 0, offset = 0) shouldBe 0
        heights.heightOf(item = 1, offset = 0) shouldBe 52
        heights.heightOf(item = 4, offset = 10) shouldBe 52 + 102 + 10
        heights.heightOf(items.startOf(1), offset = 0) shouldBe 52 + 3 * 102
    }

    @Test fun `높이로 그 줄의 첫 자리를 찾는다`() {
        heights.itemAt(51) shouldBe (0 to 51)
        heights.itemAt(164) shouldBe (4 to 10)
        heights.itemAt(358) shouldBe (items.startOf(1) to 0)
    }

    @Test fun `높이로 찾은 자리는 다시 그 높이다`() {
        for (height in 0..heights.scrollable) {
            val (item, offset) = heights.itemAt(height)
            heights.heightOf(item, offset) shouldBe height
        }
    }

    @Test fun `머리글이 없으면 첫 줄이 맨 위부터 온다`() {
        val day = GridItems(photosByMonth(YearMonth.of(2026, 3) to 100), hasHeaders = false)
        val heights = GridHeights(day, columns = 3, GridMeasure(viewport = 500, width = 304, header = 0, gap = 2))

        heights.heightOf(item = 0, offset = 5) shouldBe 5
        heights.heightOf(item = 3, offset = 0) shouldBe 102
        heights.itemAt(102) shouldBe (3 to 0)
        heights.scrollable shouldBe 34 * 102 - 2 - 500
    }
}
