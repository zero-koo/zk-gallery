package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Density
import io.kotest.matchers.shouldBe
import org.junit.Test

class PinchTest {
    private val narrow = Density.choices(ScreenWidth.Narrow)

    @Test fun `벌리면 열이 줄고 오므리면 늘며, 15퍼센트 아래는 바꾸지 않는다`() {
        listOf(1.14f, 0.86f, 1.2f, 1.6f, 3f, 0.8f, 0.5f, 0.3f).map { Density.Three.afterPinch(it, narrow) } shouldBe
            listOf(
                Density.Three,
                Density.Three,
                Density.Two,
                Density.Two,
                Density.Two,
                Density.Four,
                Density.Six,
                Density.Six,
            )
        Density.Six.afterPinch(3f, narrow) shouldBe Density.Two
    }

    @Test fun `더 갈 곳이 없으면 그대로다`() {
        Density.Two.afterPinch(2f, narrow) shouldBe Density.Two
        Density.Six.afterPinch(0.5f, narrow) shouldBe Density.Six
        Density.Six.afterPinch(0.5f, Density.choices(ScreenWidth.Wide)) shouldBe Density.Eight
    }
}
