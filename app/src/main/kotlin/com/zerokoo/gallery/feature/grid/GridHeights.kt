package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.core.ui.ScrollHeights
import kotlin.math.ceil

/** 칸의 한 변. */
fun cellSize(
    width: Int,
    gap: Float,
    columns: Int,
): Float = (width - gap * (columns - 1)) / columns

/** 놓인 격자의 크기. 모두 픽셀이다. [dayGap] 은 날과 날 사이다. */
data class GridMeasure(
    val viewport: Int,
    val width: Int,
    val gap: Int,
    val dayGap: Int,
)

/** 격자 전체의 높이와, 높이와 자리를 서로 바꾸는 표. 칸과 틈의 높이가 모두 같아서 놓아 보지 않아도 셀 수 있다. */
class GridHeights(
    private val items: GridItems,
    private val columns: Int,
    private val measure: GridMeasure,
) : ScrollHeights {
    override val viewport: Int get() = measure.viewport

    /** 나머지 픽셀은 앞쪽 열이 나눠 갖는다. 줄의 높이는 가장 큰 칸을 따른다. */
    private val row = ceil(cellSize(measure.width, measure.gap.toFloat(), columns)).toInt() + measure.gap

    /** 날마다 첫 줄의 높이. 마지막은 격자의 끝이다. */
    private val tops = items.photos.days.runningFold(0) { top, day -> top + rowsOf(day.photos.size) * row - measure.gap + measure.dayGap }

    override val scrollable: Int = (tops.last() - measure.gap - measure.viewport).coerceAtLeast(0)

    private fun rowsOf(photos: Int) = (photos + columns - 1) / columns

    /** 틈은 그날의 마지막 줄 다음 줄로 센다. */
    private fun rowIn(
        day: Int,
        item: Int,
    ): Int {
        val photos =
            items.photos.days[day]
                .photos.size
        val inDay = item - items.startOf(day)
        return if (inDay < photos) inDay / columns else rowsOf(photos)
    }

    fun heightOf(
        item: Int,
        offset: Int,
    ): Int {
        val day = items.dayOf(item)
        return tops[day] + rowIn(day, item) * row + offset
    }

    override fun itemAt(height: Int): Pair<Int, Int> {
        val day = tops.binarySearch(height).let { if (it >= 0) it else -it - 2 }
        val inDay = height - tops[day]
        val photos =
            items.photos.days[day]
                .photos.size
        return items.startOf(day) + (inDay / row * columns).coerceAtMost(photos) to inDay % row
    }
}
