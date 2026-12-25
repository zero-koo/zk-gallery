package com.zerokoo.gallery.feature.viewer

import androidx.compose.runtime.saveable.SaverScope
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

    /** 화면 가운데에 놓인 곳. 사진의 너비와 높이를 1로 본다. */
    private fun ZoomState.middle(photo: Size): Offset =
        Offset(0.5f - offset.x / (photo.width * scale), 0.5f - offset.y / (photo.height * scale))

    @Test
    fun `folding or unfolding keeps the zoom and the place in the middle`() {
        zoom.pinch(Offset(-300f, 200f), Offset.Zero, by = 4f)
        val seen = zoom.middle(Size(1000f, 750f))

        zoom.fit(Size(2400f, 1800f), IntSize(12_000, 9_000))

        zoom.scale shouldBe 4f
        val unfolded = zoom.middle(Size(2400f, 1800f))
        unfolded.x shouldBe (seen.x plusOrMinus 0.001f)
        unfolded.y shouldBe (seen.y plusOrMinus 0.001f)
    }

    /** 펼친 화면은 가로가 길어 가장자리가 가운데로 밀린다. 접으면 다시 가장자리여야 한다. */
    @Test
    fun `the edge that was seen comes back after unfolding and folding`() {
        zoom.pinch(Offset.Zero, Offset.Zero, by = 2f)
        zoom.pan(Offset(-9_999f, 0f))
        val before = zoom.offset

        zoom.fit(Size(2400f, 800f), IntSize(12_000, 9_000))
        zoom.fit(Size(1000f, 2000f), IntSize(12_000, 9_000))

        zoom.scale shouldBe 2f
        zoom.offset.x shouldBe (before.x plusOrMinus 0.1f)
    }

    @Test
    fun `a screen made again shows the same zoom and place, even at another size`() {
        zoom.pinch(Offset(-300f, 200f), Offset.Zero, by = 4f)
        val seen = zoom.middle(Size(1000f, 750f))

        val again = saveAndRestore(saveAndRestore(zoom))
        again.fit(Size(2400f, 1800f), IntSize(12_000, 9_000))

        again.scale shouldBe 4f
        val unfolded = again.middle(Size(2400f, 1800f))
        unfolded.x shouldBe (seen.x plusOrMinus 0.001f)
        unfolded.y shouldBe (seen.y plusOrMinus 0.001f)
    }

    @Test
    fun `a photo spread before its size is known is still there when it is`() {
        val early = ZoomState()
        early.pinch(Offset(-300f, 200f), Offset(10f, 10f), by = 3f)

        early.fit(Size(1000f, 2000f), IntSize(12_000, 9_000))

        early.scale shouldBe 3f
        early.offset.getDistance() shouldBe 0f
        early.sharpPart.shouldNotBeNull()
    }

    private fun saveAndRestore(zoom: ZoomState): ZoomState =
        with(ZoomState.Saver) {
            restore(SaverScope { true }.save(zoom).shouldNotBeNull()).shouldNotBeNull()
        }
}
