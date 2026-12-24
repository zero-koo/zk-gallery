package com.zerokoo.gallery.feature.viewer

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.IntSize
import io.kotest.matchers.floats.plusOrMinus
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test

/** 1000×2000 화면에 놓인 12000×9000 사진. 화면에서는 1000×750 이다. */
class ZoomStateTest {

    private val zoom = ZoomState().apply { fit(Size(1000f, 2000f), IntSize(12_000, 9_000)) }

    @Test
    fun `the point between the fingers stays between them`() {
        zoom.pinch(center = Offset(200f, 0f), pan = Offset.Zero, by = 4f)
        // 200 에 있던 점은 4배가 되어도 200 에 있다.
        200f * zoom.scale + zoom.offset.x shouldBe (200f plusOrMinus 0.01f)
    }

    @Test
    fun `a photo grows until one of its pixels fills one of the screen`() {
        zoom.pinch(Offset.Zero, Offset.Zero, by = 100f)
        zoom.scale shouldBe (12f plusOrMinus 0.001f)
    }

    @Test
    fun `a small photo can still be made four times larger`() {
        val small = ZoomState().apply { fit(Size(1000f, 2000f), IntSize(100, 100)) }
        small.pinch(Offset.Zero, Offset.Zero, by = 100f)
        small.scale shouldBe 4f
    }

    @Test
    fun `dragging stops at the edge and there the next photo can come`() {
        zoom.pinch(Offset.Zero, Offset.Zero, by = 2f)
        zoom.canPan(-10f) shouldBe true
        zoom.pan(Offset(-9_999f, 0f))
        zoom.offset shouldBe Offset(-500f, 0f)
        zoom.canPan(-10f) shouldBe false
        zoom.canPan(10f) shouldBe true
    }

    @Test
    fun `the original is read only above twice the size`() {
        zoom.pinch(Offset.Zero, Offset.Zero, by = 2f)
        zoom.sharpPart shouldBe null
    }

    @Test
    fun `only what the screen shows is read from the original`() {
        zoom.pinch(Offset.Zero, Offset.Zero, by = 10f)
        zoom.pan(Offset(99_999f, 99_999f))
        // 10배면 10000×7500 이고 왼쪽 위의 화면 하나가 보인다.
        val part = zoom.sharpPart.shouldNotBeNull()
        part.area.left shouldBe (0f plusOrMinus 0.0001f)
        part.area.top shouldBe (0f plusOrMinus 0.0001f)
        part.area.right shouldBe (0.1f plusOrMinus 0.0001f)
        part.area.bottom shouldBe (2000f / 7500f plusOrMinus 0.0001f)
        part.screen shouldBe IntSize(1000, 2000)
    }
}
