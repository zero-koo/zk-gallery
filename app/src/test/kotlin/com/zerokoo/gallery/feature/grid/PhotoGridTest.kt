package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoMonth
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.photosByMonth
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.floats.plusOrMinus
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
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 1)
    val compose = screenRule()

    private lateinit var state: LazyGridState
    private var photos by mutableStateOf(
        photosByMonth(YearMonth.of(2026, 6) to 90, YearMonth.of(2026, 5) to 90, YearMonth.of(2026, 4) to 90),
    )
    private var density by mutableStateOf(Density.Three)
    private var shown by mutableStateOf(true)
    private var viewedId by mutableStateOf<Long?>(null)
    private var width by mutableStateOf(411.dp)
    private var bottomBar by mutableStateOf(24.dp)

    private fun show() {
        compose.setContent {
            // 메뉴에서 다른 자리에 갔다 오는 것처럼 상태만 남기고 화면을 뺐다 넣는다.
            val holder = rememberSaveableStateHolder()
            GalleryTheme {
                if (shown) {
                    holder.SaveableStateProvider("photos") {
                        state = rememberLazyGridState()
                        Box(if (width == 0.dp) Modifier.size(0.dp) else Modifier.width(width)) {
                            PhotoGrid(
                                items = GridItems(photos),
                                density,
                                choices = Density.entries,
                                onChooseDensity = { density = it },
                                state,
                                barColor = Color.White,
                                contentPadding = PaddingValues(bottom = bottomBar),
                                favoriteIds = emptySet(),
                                viewedId,
                                onOpen = { viewedId = it },
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    private fun scrollTo(
        id: Long,
        offset: Int = 0,
    ) {
        compose.runOnIdle { runBlocking { state.scrollToItem(GridItems(photos).itemOf(id)!!, offset) } }
        compose.waitForIdle()
    }

    private fun change(photos: PhotosByMonth) {
        this.photos = photos
        compose.waitForIdle()
    }

    /** 화면에 보이는 사진 가운데 맨 처음 것의 id 와 높이. */
    private fun top(): Pair<Any, Int> =
        compose.runOnIdle {
            state.layoutInfo.visibleItemsInfo
                .first { it.key is Long }
                .let { it.key to it.offset.y }
        }

    private fun PhotosByMonth.plusNewer(
        count: Int,
        month: YearMonth = YearMonth.of(2026, 7),
    ) = copy(months = listOf(PhotoMonth(month, List(count) { GridPhoto(10_000L + count - it, 0L, 0L) })) + months)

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

    @Test fun `전체 화면에서 멀리 넘기고 돌아오면 그 사진이 보이고, 그 뒤에 다른 자리에 갔다 오면 보던 사진이 남는다`() {
        show()
        compose.onAllNodes(hasClickAction()).onFirst().performClick()
        shown = false
        compose.waitForIdle()
        viewedId = 90
        shown = true
        compose.waitForIdle()
        state.layoutInfo.visibleItemsInfo.map { it.key } shouldContain 90L

        scrollTo(id = 200)
        val seen = top()
        shown = false
        compose.waitForIdle()
        shown = true
        compose.waitForIdle()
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

    private val narrow = 411.dp to Density.Three
    private val wide = 852.dp to Density.Six

    /** 위에 붙은 달 머리글 바로 아래에 보이는 줄의 id 와, 그 줄의 얼마가 위로 가려졌는지. */
    private fun topRow(): Pair<List<Any>, Float> =
        compose.runOnIdle {
            val header =
                state.layoutInfo.visibleItemsInfo
                    .first { it.key !is Long }
                    .size.height
            val row =
                state.layoutInfo.visibleItemsInfo.filter {
                    it.key is Long && it.offset.y <= header && it.offset.y + it.size.height > header
                }
            row.map { it.key } to (header - row.first().offset.y).toFloat() / row.first().size.height
        }

    private fun resize(to: Pair<Dp, Density>) {
        width = to.first
        density = to.second
    }

    /** 접거나 펴서 화면이 다시 만들어지는 것과, 화면은 그대로 있고 크기만 바뀌는 것. */
    private val ways =
        mapOf<String, (Pair<Dp, Density>) -> Unit>(
            "다시 만들어짐" to { to ->
                shown = false
                compose.waitForIdle()
                resize(to)
                shown = true
            },
            "크기만 바뀜" to ::resize,
            // 창이 새로 붙으면 시스템 막대의 여백을 첫 화면을 놓은 뒤에 안다.
            "여백이 늦게 들어옴" to { to ->
                shown = false
                compose.waitForIdle()
                resize(to)
                bottomBar = 0.dp
                shown = true
                compose.waitForIdle()
                bottomBar = 24.dp
            },
            // 메뉴가 아래에서 옆으로 옮겨 가는 동안 격자에 자리를 주지 않는 때가 있다.
            "잠깐 자리가 없음" to { to ->
                width = 0.dp
                bottomBar = 0.dp
                compose.waitForIdle()
                resize(to)
                bottomBar = 24.dp
            },
        )

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `접고 펴도 맨 위에 보이던 곳이 맨 위에 남고, 여러 번 되풀이해도 밀리지 않는다`() {
        show()
        // -3 은 앞의 줄이 머리글에 막 가려지고 다음 줄이 머리글에 조금 걸친 자리다.
        for ((name, fold) in ways) {
            for (offset in listOf(200, -3)) {
                withClue("$name, $offset") {
                    scrollTo(id = 137, offset)
                    val before = topRow()
                    repeat(4) {
                        fold(wide)
                        compose.waitForIdle()
                        topRow().let { (ids, hidden) ->
                            ids shouldContain before.first.first()
                            hidden shouldBe (before.second plusOrMinus 0.01f)
                        }
                        fold(narrow)
                        compose.waitForIdle()
                        topRow().let { (ids, hidden) ->
                            ids shouldBe before.first
                            hidden shouldBe (before.second plusOrMinus 0.01f)
                        }
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `맨 아래를 보다가 폈다 접으면 맨 아래에 남고, 펼쳐서 한 화면에 다 들어와도 그렇다`() {
        show()
        val short = photosByMonth(YearMonth.of(2026, 6) to 25)
        for (list in listOf(photos, short)) {
            change(list)
            for ((name, fold) in ways) {
                withClue("$name, ${list.months.size}") {
                    scrollTo(id = 1)
                    val before = topRow()
                    repeat(3) {
                        fold(wide)
                        compose.waitForIdle()
                        state.canScrollForward shouldBe false
                        fold(narrow)
                        compose.waitForIdle()
                        topRow() shouldBe before
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `맨 위를 보다가 접고 펴면 맨 위에 남는다`() {
        show()
        for ((name, fold) in ways) {
            withClue(name) {
                for (size in listOf(wide, narrow)) {
                    fold(size)
                    compose.waitForIdle()
                    state.canScrollBackward shouldBe false
                }
            }
        }
    }

    @Test fun `넘기는 동안 사진이 더해져도 멈추지 않는다`() {
        show()
        scrollTo(id = 180)
        compose.mainClock.autoAdvance = false
        compose.onRoot().performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(50L)
        val before =
            state.layoutInfo.visibleItemsInfo
                .first { it.key is Long }
                .key as Long

        photos = photos.plusNewer(3)
        compose.mainClock.advanceTimeBy(50L)

        state.isScrollInProgress shouldBe true
        val still =
            state.layoutInfo.visibleItemsInfo
                .first { it.key is Long }
                .key as Long
        (before - still in 0L..30L) shouldBe true
        compose.mainClock.autoAdvance = true
    }

    @Test fun `넘기면 보고 있는 달의 머리글이 위에 붙는다`() {
        show()
        for ((id, month) in listOf(200L to "2026년 6월", 180L - 45 to "2026년 5월", 45L to "2026년 4월")) {
            scrollTo(id)
            compose
                .onNodeWithText(month)
                .fetchSemanticsNode()
                .boundsInRoot.top shouldBe 0f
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

    /** 화면 가운데서 [scale] 배로 벌리거나 오므린다. 두 손가락은 위아래로 놓는다. */
    private fun pinch(
        scale: Float,
        at: Float = 1000f,
    ) {
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            val (from, to) = if (scale > 1f) 200f to 200f * scale else 600f to 600f * scale
            val x = centerX - 50f
            pinch(Offset(x, at - from), Offset(x, at - to), Offset(x, at + from), Offset(x, at + to))
        }
        compose.waitForIdle()
    }

    /** 그 높이에 있는 사진의 id. */
    private fun photoAt(y: Int): Any =
        compose.runOnIdle {
            val x = state.layoutInfo.viewportSize.width / 2 - 50
            state.layoutInfo.visibleItemsInfo
                .first {
                    it.key is Long && y in it.offset.y..it.offset.y + it.size.height && x in it.offset.x..it.offset.x + it.size.width
                }.key
        }

    private fun isAcross(id: Any): Boolean =
        compose.runOnIdle {
            state.layoutInfo.visibleItemsInfo.any { it.key == id && 1000 in it.offset.y..it.offset.y + it.size.height }
        }

    @Test fun `벌리고 오므리면 열 수가 바뀌고 두 손가락 사이의 사진이 그 자리에 남는다`() {
        show()
        scrollTo(id = 130, offset = 37)
        for ((scale, columns) in listOf(
            0.75f to Density.Four,
            0.6f to Density.Six,
            1.5f to Density.Four,
            1.4f to Density.Three,
            1.5f to Density.Two,
        )) {
            val held = photoAt(1000)
            pinch(scale)
            density shouldBe columns
            withClue("$columns") { isAcross(held) shouldBe true }
        }
    }

    @Test fun `조금 벌린 것은 열 수도 자리도 바꾸지 않는다`() {
        show()
        scrollTo(id = 130, offset = 37)
        val seen = top()
        pinch(1.1f)
        pinch(0.9f)
        density shouldBe Density.Three
        top() shouldBe seen
    }

    @Test fun `두 손가락으로 벌리는 동안에는 격자가 넘어가지 않는다`() {
        show()
        scrollTo(id = 130, offset = 37)
        val seen = top()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(0, Offset(300f, 900f))
            down(1, Offset(300f, 1300f))
            repeat(10) {
                moveBy(0, Offset(0f, -40f), delayMillis = 0)
                moveBy(1, Offset(0f, -40f))
            }
            up(1)
            repeat(5) { moveBy(0, Offset(0f, -40f)) }
            up(0)
        }
        compose.waitForIdle()
        top() shouldBe seen
    }

    @Test fun `머리글을 사이에 두고 벌려도 그 아래 사진이 제자리에 남는다`() {
        show()
        scrollTo(id = 100)
        val header = compose.runOnIdle { state.layoutInfo.visibleItemsInfo.last { it.contentType == ItemType.Header } }
        val y = {
            compose.runOnIdle {
                state.layoutInfo.visibleItemsInfo
                    .first { it.key == 90L }
                    .offset.y
            }
        }
        val before = y()

        pinch(1.5f, at = header.offset.y + header.size.height * 0.8f)

        density shouldBe Density.Two
        y() shouldBe before
    }

    @Test fun `시스템이 손짓을 거두어 가면 열 수를 바꾸지 않는다`() {
        show()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(0, Offset(300f, 900f))
            down(1, Offset(300f, 1100f))
            moveBy(1, Offset(0f, 300f))
            cancel()
        }
        compose.waitForIdle()
        density shouldBe Density.Three
    }

    @Test fun `손잡이가 보이는 동안 격자가 한 화면 안으로 줄어도 된다`() {
        show()
        dragHandle(300f) { change(photosByMonth(YearMonth.of(2026, 6) to 4)) }
        compose.onNodeWithTag("fast-scroller").assertDoesNotExist()

        change(photosByMonth(YearMonth.of(2026, 6) to 300))
        compose.mainClock.advanceTimeBy(3_000L)
        compose.onNodeWithTag("fast-scroller").assertDoesNotExist()
    }

    /** 넘겨서 손잡이를 부른 뒤 [dy] 만큼 끈 채로 [check] 한다. */
    private fun dragHandle(
        dy: Float,
        check: () -> Unit,
    ) {
        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        val handle = compose.onNodeWithTag("fast-scroller")
        handle.performTouchInput {
            down(center)
            moveBy(Offset(0f, dy))
        }
        compose.mainClock.advanceTimeBy(100L)
        check()
        handle.performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
    }

    @Test fun `손잡이를 끝까지 끌면 마지막 사진까지 간다`() {
        show()
        dragHandle(5_000f) { state.canScrollForward shouldBe false }
        dragHandle(-5_000f) { state.canScrollBackward shouldBe false }
    }

    @Test fun `손잡이 옆의 달은 위에 붙은 머리글의 달과 같다`() {
        change(photosByMonth(*(12 downTo 1).map { YearMonth.of(2025, it) to it * 13 }.toTypedArray()))
        show()
        for (dy in listOf(300f, 200f, 200f, 300f, -600f)) {
            dragHandle(dy) {
                val label =
                    compose
                        .onNodeWithTag("fast-scroller-month")
                        .fetchSemanticsNode()
                        .config[SemanticsProperties.Text]
                        .single()
                        .text
                val pinned =
                    compose
                        .onAllNodes(hasText("2025년", substring = true) and !hasTestTag("fast-scroller-month"))
                        .fetchSemanticsNodes()
                        .minBy { kotlin.math.abs(it.positionInRoot.y) }
                label shouldBe pinned.config[SemanticsProperties.Text].single().text
            }
        }
    }

    @Test fun `화면 몇 개뿐인 격자에는 손잡이가 없다`() {
        change(photosByMonth(YearMonth.of(2026, 6) to 40))
        show()
        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        compose.onNodeWithTag("fast-scroller").assertDoesNotExist()
    }

    private fun SemanticsNode.descendants(): List<SemanticsNode> = children.flatMap { listOf(it) + it.descendants() }
}
