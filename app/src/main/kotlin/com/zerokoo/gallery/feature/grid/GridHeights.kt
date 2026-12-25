package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.core.ui.ScrollHeights
import kotlin.math.ceil

/** 칸의 한 변. */
fun cellSize(
    width: Int,
    gap: Float,
    columns: Int,
): Float = (width - gap * (columns - 1)) / columns

/** 놓인 격자의 크기. 모두 픽셀이다. 머리글이 없는 격자의 [header] 는 쓰지 않는다. */
data class GridMeasure(
    val viewport: Int,
    val width: Int,
    val header: Int,
    val gap: Int,
)

/** 격자 전체의 높이와, 높이와 자리를 서로 바꾸는 표. 머리글과 칸의 높이가 모두 같아서 놓아 보지 않아도 셀 수 있다. */
class GridHeights(
    private val items: GridItems,
    private val columns: Int,
    private val measure: GridMeasure,
) : ScrollHeights {
    override val viewport: Int get() = measure.viewport

    /** 나머지 픽셀은 앞쪽 열이 나눠 갖는다. 줄의 높이는 가장 큰 칸을 따른다. */
    private val row = ceil(cellSize(measure.width, measure.gap.toFloat(), columns)).toInt() + measure.gap
    private val header = (measure.header + measure.gap) * items.headersPerMonth

    /** 달마다 머리글의 높이. 마지막은 격자의 끝이다. */
    private val tops = items.photos.months.runningFold(0) { top, month -> top + header + month.photos.size.ceilDiv(columns) * row }

    override val scrollable: Int = (tops.last() - measure.gap - measure.viewport).coerceAtLeast(0)

    fun heightOf(
        item: Int,
        offset: Int,
    ): Int {
        val month = items.monthOf(item)
        val photo = item - items.startOf(month) - items.headersPerMonth
        return tops[month] + offset + if (photo < 0) 0 else header + photo / columns * row
    }

    override fun itemAt(height: Int): Pair<Int, Int> {
        val month = tops.binarySearch(height).let { if (it >= 0) it else -it - 2 }
        val inMonth = height - tops[month]
        if (inMonth < header) return items.startOf(month) to inMonth
        val line = (inMonth - header) / row
        return items.startOf(month) + items.headersPerMonth + line * columns to inMonth - header - line * row
    }

    private fun Int.ceilDiv(other: Int) = (this + other - 1) / other
}
