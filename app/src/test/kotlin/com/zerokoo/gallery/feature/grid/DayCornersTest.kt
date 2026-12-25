package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import io.kotest.matchers.shouldBe
import org.junit.Test

class DayCornersTest {
    /** 둥근 모서리를 왼쪽 위, 오른쪽 위, 왼쪽 아래, 오른쪽 아래 순으로 적는다. */
    private fun corners(
        count: Int,
        columns: Int = 4,
    ) = List(count) { index ->
        val shape = dayCorners(index, count, columns) as? RoundedCornerShape ?: return@List "...."
        listOf(shape.topStart, shape.topEnd, shape.bottomStart, shape.bottomEnd).joinToString("") {
            if (it == CornerSize(0.dp)) "." else "o"
        }
    }

    @Test fun `줄이 다 찬 날은 네 귀가 둥글다`() {
        corners(8) shouldBe listOf("o...", "....", "....", ".o..", "..o.", "....", "....", "...o")
        corners(4) shouldBe listOf("o.o.", "....", "....", ".o.o")
    }

    @Test fun `마지막 줄이 다 차지 않으면 그 끝은 각지다`() {
        corners(6) shouldBe listOf("o...", "....", "....", ".o..", "..o.", "....")
        corners(1) shouldBe listOf("o.o.")
    }
}
