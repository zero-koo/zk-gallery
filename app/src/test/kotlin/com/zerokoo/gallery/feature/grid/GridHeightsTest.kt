package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.support.photosByDay
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.YearMonth

class GridHeightsTest {
    /** 28일에 7장, 27일에 7장, 26일에 6장. 세 열이라 석 줄, 석 줄, 두 줄이다. */
    private val items = GridItems(photosByDay(YearMonth.of(2026, 3) to 20, perDay = 7))

    /** 칸은 100, 줄은 102 다. 하루는 줄의 높이에서 마지막 사진 사이를 빼고 날 사이 12 를 더한 것이다. */
    private val heights = GridHeights(items, columns = 3, GridMeasure(viewport = 500, width = 304, gap = 2, dayGap = 12))
    private val day = 3 * 102 - 2 + 12

    @Test fun `날마다 줄의 높이와 날 사이를 더한다`() {
        heights.heightOf(item = 0, offset = 5) shouldBe 5
        heights.heightOf(item = 3, offset = 10) shouldBe 102 + 10
        heights.heightOf(items.startOf(1) - 1, offset = 0) shouldBe 3 * 102
        heights.heightOf(items.startOf(1), offset = 0) shouldBe day
        // 마지막 날의 아래에도 틈이 있고, 그 뒤에는 사진 사이가 없다.
        heights.scrollable shouldBe 2 * day + (2 * 102 - 2 + 12) - 2 - 500
    }

    @Test fun `높이로 그 줄의 첫 자리를 찾는다`() {
        heights.itemAt(112) shouldBe (3 to 10)
        heights.itemAt(3 * 102 + 1) shouldBe (items.startOf(1) - 1 to 1)
        heights.itemAt(day) shouldBe (items.startOf(1) to 0)
    }

    @Test fun `높이로 찾은 자리는 다시 그 높이다`() {
        for (height in 0..heights.scrollable) {
            val (item, offset) = heights.itemAt(height)
            heights.heightOf(item, offset) shouldBe height
        }
    }
}
