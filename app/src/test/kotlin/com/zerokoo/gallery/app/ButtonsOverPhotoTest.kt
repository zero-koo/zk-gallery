package com.zerokoo.gallery.app

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.core.graphics.get
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.feature.grid.GridContent
import com.zerokoo.gallery.feature.grid.GridItems
import com.zerokoo.gallery.feature.grid.GridSelection
import com.zerokoo.gallery.feature.grid.GridUiState
import com.zerokoo.gallery.feature.viewer.ViewerContent
import com.zerokoo.gallery.feature.viewer.ViewerPages
import com.zerokoo.gallery.feature.viewer.ViewerUiState
import com.zerokoo.gallery.support.DrawnDecoder
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.NoSheets
import com.zerokoo.gallery.support.TODAY
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.noViewerActions
import com.zerokoo.gallery.support.photosOn
import com.zerokoo.gallery.support.pixels
import com.zerokoo.gallery.support.screenRule
import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.shouldBeLessThan
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

/** 여닫은 뒤로 이만큼 그리면 단추는 다 나타났지만 사진은 아직 움직이는 중이다. */
private const val NEARLY_DONE = 21
private const val HALFWAY = 8
private const val JUST_STARTED = 2

/** 0~255 가운데. 남은 움직임으로 달라지는 것은 이보다 작다. */
private const val SEEN_AS_JUMP = 4.0

/** 사진 위에 뜬 것이 없는 곳에는 전체 화면의 검은 바탕이 조금 남아 있다. */
private const val SEEN_THROUGH_BLACK = 8.0

/** 사진이 커지고 작아지는 동안 그 위에 뜬 것들. */
@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ButtonsOverPhotoTest(
    private val name: String,
    private val qualifiers: String,
    private val photoUnderMenu: Long,
) {
    private val compose = screenRule()
    private val photos = photosOn(TODAY to 90)
    private var closeViewer = {}

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() = RuntimeEnvironment.setQualifiers(qualifiers)
                },
            ).around(DrawnPhotos())
            .around(compose)

    private fun showApp() {
        compose.setContent {
            GalleryTheme {
                GalleryApp(
                    photos = { viewedId, onOpen ->
                        GridContent(
                            state = GridUiState(GridItems(photos)),
                            partialAccess = false,
                            onPickPhotos = {},
                            onOpenCamera = {},
                            onChooseDensity = { _, _ -> },
                            viewedId = viewedId,
                            onOpen = onOpen,
                            selection = GridSelection(emptySet(), onSelect = {}, onStart = {}, onEnd = {}) {},
                        )
                    },
                    calendar = {},
                    day = { _, _, _ -> },
                    map = { _, _ -> },
                    place = { _, _, _ -> },
                    favorites = { _, _, _ -> },
                    trash = {},
                    albums = { _, _ -> },
                    album = { _, _, _ -> },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> },
                    viewer = { _, onBack ->
                        closeViewer = onBack
                        val pages = ViewerPages.of(photos.zone, photos.days.flatMap { it.photos }, photoUnderMenu, old = null)
                        ViewerContent(
                            ViewerUiState(pages, TODAY),
                            decoder = DrawnDecoder(),
                            barsShown = true,
                            actions = noViewerActions(),
                            sheets = NoSheets,
                        )
                    },
                )
            }
        }
        compose.waitForIdle()
    }

    private fun open() = compose.onNodeWithTag("photo-$photoUnderMenu").performSemanticsAction(SemanticsActions.OnClick)

    private fun tab(tab: Tab) {
        compose.onNodeWithTag("tab-${tab.name}").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    private fun advance(frames: Int) = repeat(frames) { compose.mainClock.advanceTimeByFrame() }

    private fun captureAfter(
        frames: Int,
        change: String,
    ) {
        advance(frames)
        captureScreenRoboImage("src/test/snapshots/change-$change-$name.png")
    }

    /** 움직임이 거의 끝났을 때와 끝난 뒤에 [shown] 이 같아 보인다. */
    private fun shouldNotJumpAtTheEnd(shown: Map<String, SemanticsNodeInteraction>) = shouldNotChangeAtTheEnd(areas(shown))

    private fun shouldNotChangeAtTheEnd(
        areas: Map<String, Rect>,
        limit: Double = SEEN_AS_JUMP,
    ) {
        val before = compose.activity.window.pixels()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        shouldLookTheSame(areas, before, compose.activity.window.pixels(), limit)
    }

    private fun areas(shown: Map<String, SemanticsNodeInteraction>) = shown.mapValues { it.value.fetchSemanticsNode().boundsInRoot }

    private fun shouldLookTheSame(
        areas: Map<String, Rect>,
        one: Bitmap,
        other: Bitmap,
        limit: Double = SEEN_AS_JUMP,
    ) = areas.forEach { (name, area) ->
        withClue(name) { differenceIn(area, one, other) shouldBeLessThan limit }
    }

    private fun differenceIn(
        area: Rect,
        one: Bitmap,
        other: Bitmap,
    ): Double {
        val differences =
            (area.top.toInt() until area.bottom.toInt() step 2).flatMap { y ->
                (area.left.toInt() until area.right.toInt() step 2).map { x ->
                    val (a, b) = one[x, y] to other[x, y]
                    listOf(16, 8, 0).sumOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)) } / 3.0
                }
            }
        return differences.average()
    }

    @Test
    fun `the growing photo stays under the buttons`() {
        showApp()
        compose.mainClock.autoAdvance = false
        open()
        captureAfter(HALFWAY, "photo-grows")

        advance(NEARLY_DONE - HALFWAY)
        shouldNotJumpAtTheEnd(
            mapOf(
                "뒤로" to compose.onNode(hasContentDescription("뒤로")),
                "날짜" to compose.onNode(hasText("6월 28일", substring = true)),
                "사진 띠" to compose.onNodeWithTag("filmstrip"),
                "즐겨찾기" to compose.onNode(hasText("즐겨찾기")),
            ),
        )
    }

    @Test
    fun `the shrinking photo stays under the title and the menu`() {
        showApp()
        open()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { closeViewer() }
        captureAfter(HALFWAY, "photo-shrinks")

        advance(NEARLY_DONE - HALFWAY)
        shouldNotJumpAtTheEnd(titleAndMenu())
    }

    /** 다 열리기 전에 뒤로 가면 Navigation 이 전체 화면 밑의 화면을 아직 돌아오는 중으로 남겨 둔다. */
    @Test
    fun `the title stays over the photo after going back too soon`() {
        showApp()
        compose.mainClock.autoAdvance = false
        open()
        advance(HALFWAY)
        compose.runOnUiThread { closeViewer() }
        compose.mainClock.autoAdvance = true
        tab(Tab.Calendar)
        tab(Tab.Photos)

        val before = compose.activity.window.pixels()
        compose.mainClock.autoAdvance = false
        open()
        advance(JUST_STARTED)
        shouldLookTheSame(areas(titleAndMenu()), before, compose.activity.window.pixels())
    }

    @Test
    fun `the title of a screen left while the photo shrinks leaves with it`() {
        showApp()
        val title = areas(mapOf("고르기" to compose.onNodeWithTag("select")))
        open()
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { closeViewer() }
        advance(HALFWAY)
        compose.onNodeWithTag("tab-${Tab.Calendar.name}").performSemanticsAction(SemanticsActions.OnClick)
        advance(NEARLY_DONE - HALFWAY)
        shouldNotChangeAtTheEnd(title, SEEN_THROUGH_BLACK)
    }

    private fun titleAndMenu() =
        Tab.entries.associate { it.name to compose.onNodeWithTag("tab-${it.name}") } +
            mapOf("고르기" to compose.onNodeWithTag("select"), "더보기" to compose.onNodeWithTag("more"))

    companion object {
        @JvmStatic
        @Parameters(name = "{0}")
        fun devices(): List<Array<Any>> =
            listOf(
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 69L),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 71L),
            )
    }
}
