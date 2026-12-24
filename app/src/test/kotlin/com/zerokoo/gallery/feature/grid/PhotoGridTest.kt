package com.zerokoo.gallery.feature.grid

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoMonth
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.photosByMonth
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.YearMonth

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class PhotoGridTest {

    @get:Rule(order = 0) val drawn = DrawnPhotos()
    @get:Rule(order = 1) val compose = createAndroidComposeRule<ComponentActivity>()

    private lateinit var state: LazyGridState
    private var photos by mutableStateOf(photosByMonth(YearMonth.of(2026, 6) to 90, YearMonth.of(2026, 5) to 90, YearMonth.of(2026, 4) to 90))
    private var shown by mutableStateOf(true)

    private fun show() {
        compose.setContent {
            // 메뉴에서 다른 자리에 갔다 오는 것처럼 상태만 남기고 화면을 뺐다 넣는다.
            val holder = rememberSaveableStateHolder()
            GalleryTheme {
                if (shown) holder.SaveableStateProvider("photos") {
                    state = rememberLazyGridState()
                    PhotoGrid(GridItems(photos), state, Color.White, PaddingValues())
                }
            }
        }
        compose.waitForIdle()
    }

    private fun scrollTo(id: Long, offset: Int = 0) {
        compose.runOnIdle { runBlocking { state.scrollToItem(GridItems(photos).itemOf(id)!!, offset) } }
        compose.waitForIdle()
    }

    private fun change(photos: PhotosByMonth) {
        this.photos = photos
        compose.waitForIdle()
    }

    /** 화면에 보이는 사진 가운데 맨 처음 것의 id 와 높이. */
    private fun top(): Pair<Any, Int> =
        compose.runOnIdle { state.layoutInfo.visibleItemsInfo.first { it.key is Long }.let { it.key to it.offset.y } }

    private fun PhotosByMonth.plusNewer(count: Int, month: YearMonth = YearMonth.of(2026, 7)) =
        copy(months = listOf(PhotoMonth(month, List(count) { GridPhoto(10_000L + count - it, 0L, 0L) })) + months)

    private fun PhotosByMonth.without(ids: LongRange) =
        copy(months = months.map { m -> m.copy(photos = m.photos.filter { it.mediaStoreId !in ids }) })

    @Test fun `최근 사진이 한꺼번에 아무리 많이 더해져도 보던 사진이 같은 높이에 남는다`() {
        show()
        for (added in listOf(1, 100, 300, 5_000)) {
            val before = photos
            scrollTo(id = 90, offset = 37)
            val seen = top()

            change(photos.plusNewer(added))

            top() shouldBe seen
            change(before)
        }
    }

    @Test fun `보던 달에 사진이 더해지거나 앞의 사진이 지워져도 보던 사진이 화면 위에 남는다`() {
        show()
        scrollTo(id = 90)
        val (seen, y) = top()

        change(photos.without(200L..262L))

        top() shouldBe (seen to y)
    }

    @Test fun `보던 사진이 모두 지워지면 그다음 사진이 나온다`() {
        show()
        scrollTo(id = 90)

        change(photos.without(31L..90L))

        top().first shouldBe 30L
    }

    @Test fun `맨 위를 보고 있으면 새로 들어온 사진이 보인다`() {
        show()
        change(photos.plusNewer(100))
        top().first shouldBe 10_100L
    }

    @Test fun `다른 자리에 갔다 와도 보던 사진이 남고, 그 사이에 사진이 더해져도 그렇다`() {
        show()
        scrollTo(id = 90)
        val seen = top()

        shown = false
        compose.waitForIdle()
        shown = true
        compose.waitForIdle()
        top() shouldBe seen

        change(photos.plusNewer(300))
        top() shouldBe seen
    }

    @Test fun `앱이 끝났다 되살아나는 사이에 사진이 더해져도 보던 사진이 남는다`() {
        show()
        scrollTo(id = 90, offset = 37)
        val seen = top()

        shown = false
        compose.waitForIdle()
        photos = photos.plusNewer(300)
        shown = true
        compose.waitForIdle()

        top() shouldBe seen
    }

    @Test fun `넘기는 동안 사진이 더해져도 멈추지 않는다`() {
        show()
        scrollTo(id = 180)
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(50L)
        val before = state.layoutInfo.visibleItemsInfo.first { it.key is Long }.key as Long

        photos = photos.plusNewer(3)
        compose.mainClock.advanceTimeBy(50L)

        state.isScrollInProgress shouldBe true
        val still = state.layoutInfo.visibleItemsInfo.first { it.key is Long }.key as Long
        ((before - still) in 0L..30L) shouldBe true
        compose.mainClock.autoAdvance = true
    }

    @Test fun `넘기면 보고 있는 달의 머리글이 위에 붙는다`() {
        show()
        for ((id, month) in listOf(200L to "2026년 6월", 180L - 45 to "2026년 5월", 45L to "2026년 4월")) {
            scrollTo(id)
            compose.onNodeWithText(month).fetchSemanticsNode().boundsInRoot.top shouldBe 0f
        }
    }

    @Test fun `낭독기는 사진마다 날짜를 읽고 머리글에는 멈추지 않는다`() {
        change(photosByMonth(null to 1, YearMonth.of(2026, 1) to 15))
        show()

        val cells = compose.onRoot().fetchSemanticsNode().descendants()
        cells.mapNotNull { it.config.getOrNull(SemanticsProperties.ContentDescription)?.single() }.let { read ->
            read.first() shouldBe "날짜를 모르는 사진"
            read[1] shouldBe "2026년 1월 28일 사진"
            read.last() shouldBe "2026년 1월 14일 사진"
        }
        val header = compose.onNodeWithText("2026년 1월").fetchSemanticsNode()
        (SemanticsProperties.HideFromAccessibility in header.config) shouldBe true
    }

    @Test
    @Config(qualifiers = "en-rUS-w411dp-h914dp-420dpi")
    fun `영어 기기에서는 영어로 읽는다`() {
        change(photosByMonth(YearMonth.of(2026, 1) to 1))
        show()
        compose.onNodeWithText("January 2026").assertExists()
        compose.onNodeWithContentDescription("Photo, January 28, 2026").assertExists()
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> = children.flatMap { listOf(it) + it.descendants() }
}
