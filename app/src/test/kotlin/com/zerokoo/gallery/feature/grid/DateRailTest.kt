package com.zerokoo.gallery.feature.grid

import io.kotest.matchers.shouldBe
import org.junit.Test

class DateRailTest {
    @Test fun `날짜는 그날과 함께 올라가다가 제목 아래에 머물고, 그날의 끝과 함께 나간다`() {
        labelTop(top = 300, bottom = 900, label = 50) shouldBe 300
        labelTop(top = -200, bottom = 900, label = 50) shouldBe 0
        labelTop(top = Int.MIN_VALUE, bottom = Int.MAX_VALUE, label = 50) shouldBe 0
        labelTop(top = -200, bottom = 30, label = 50) shouldBe -20
    }
}
