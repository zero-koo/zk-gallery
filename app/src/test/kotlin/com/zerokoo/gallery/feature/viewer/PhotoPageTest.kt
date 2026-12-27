package com.zerokoo.gallery.feature.viewer

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.createBitmap
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.image.PhotoPart
import com.zerokoo.gallery.core.image.VisiblePart
import com.zerokoo.gallery.core.image.WholePhoto
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 화면이 잠깐 멈추면 그림이 한 프레임에 여럿 온다. 그려지지 않은 것도 GC 를 기다리지 않고 놓는다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PhotoPageTest {
    @get:Rule
    val compose = screenRule()

    private val small = createBitmap(40, 30)
    private val whole = createBitmap(400, 300)
    private val parts = List(3) { createBitmap(80, 160) }
    private var isOpen by mutableStateOf(true)
    private var onPartsGiven = {}
    private var wasLetGoBeforeNextFrame: Boolean? = null
    private val moreParts = Channel<Bitmap>()

    /** 있는 것을 쉬지 않고 모두 준다. */
    private val decoder =
        object : PhotoDecoder {
            override suspend fun preview(uri: Uri): Bitmap = small

            override suspend fun whole(
                uri: Uri,
                bounds: IntSize,
            ) = WholePhoto(whole, IntSize(4000, 3000))

            override fun parts(
                uri: Uri,
                visible: Flow<VisiblePart>,
            ): Flow<PhotoPart> =
                flow {
                    val area = visible.first().area
                    parts.forEach { emit(PhotoPart(it, area)) }
                    onPartsGiven()
                    for (more in moreParts) {
                        emit(PhotoPart(more, area))
                        wasLetGoBeforeNextFrame = parts.last().isRecycled
                    }
                }
        }

    private fun open() {
        compose.runOnUiThread {
            compose.activity.setContent {
                if (isOpen) {
                    PhotoPage(
                        uri = Uri.EMPTY,
                        description = "사진",
                        isCurrent = true,
                        decoder = decoder,
                        tapLabel = "",
                        onTap = {},
                        onClosing = {},
                        onClose = {},
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun zoomIn() {
        compose.onNodeWithContentDescription("사진").performTouchInput { doubleClick() }
        compose.waitForIdle()
    }

    @Test
    fun `the small picture is let go when the whole one comes before it is drawn`() {
        open()
        small.isRecycled shouldBe true
        whole.isRecycled shouldBe false
    }

    @Test
    fun `sharp parts replaced before they are drawn are let go`() {
        open()
        zoomIn()
        parts.map { it.isRecycled } shouldBe listOf(true, true, false)
        whole.isRecycled shouldBe false
    }

    @Test
    fun `a drawn sharp part is kept until the next one is drawn`() {
        open()
        zoomIn()
        moreParts.trySend(createBitmap(80, 160)).isSuccess shouldBe true
        compose.waitForIdle()
        wasLetGoBeforeNextFrame shouldBe false
        parts.last().isRecycled shouldBe true
    }

    @Test
    fun `a sharp part that came just before leaving is let go`() {
        onPartsGiven = { isOpen = false }
        open()
        zoomIn()
        (parts + whole).map { it.isRecycled } shouldBe listOf(true, true, true, true)
    }
}
