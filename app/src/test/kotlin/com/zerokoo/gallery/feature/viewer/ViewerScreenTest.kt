package com.zerokoo.gallery.feature.viewer

import android.app.Activity
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasStateDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityOptionsCompat
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.app.GalleryApp
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.feature.grid.DayScreen
import com.zerokoo.gallery.feature.grid.DayViewModel
import com.zerokoo.gallery.feature.grid.FavoritesScreen
import com.zerokoo.gallery.feature.grid.FavoritesViewModel
import com.zerokoo.gallery.feature.grid.GridContent
import com.zerokoo.gallery.feature.grid.GridItems
import com.zerokoo.gallery.feature.grid.GridUiState
import com.zerokoo.gallery.feature.grid.SelectionViewModel
import com.zerokoo.gallery.support.DrawnDecoder
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakePlaces
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoSheets
import com.zerokoo.gallery.support.NoTags
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.backGesture
import com.zerokoo.gallery.support.noViewerActions
import com.zerokoo.gallery.support.photosByDay
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.comparables.shouldBeLessThan
import io.kotest.matchers.floats.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeInRange
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.sign

/** 격자에서 열고 돌아오는 것까지 앱의 경로로 본다. 2026년 6월에 하루 한 장씩 있고, 번호가 날짜다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class ViewerScreenTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val grid = photosByDay(YearMonth.of(2026, 6) to 28)
    private val source =
        FakeMediaStorePhotoSource().apply {
            setPhotos(
                grid.days
                    .flatMap { it.photos }
                    .map { photo(it.mediaStoreId, dateTakenUtc = it.dateTakenUtc) },
            )
        }
    private val hidden = HiddenPhotos(source)

    /** 있으면 끝날 때까지 즐겨찾기를 읽지 못한다. */
    @Volatile private var readingFavorites: CompletableDeferred<Unit>? = null
    private val favorites by lazy {
        val real = FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider)
        object : FavoritesRepository by real {
            override fun favoriteIdsFlow() = real.favoriteIdsFlow().onStart { readingFavorites?.await() }
        }
    }

    /** 있으면 끝날 때까지 사진 한 장을 읽지 못한다. */
    @Volatile private var readingPhoto: CompletableDeferred<Unit>? = null

    /** 휴지통으로 보낼지 시스템이 물은 사진. */
    private val asked = CopyOnWriteArrayList<Long>()
    private val repository by lazy {
        val real = PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
        object : PhotoRepository by real {
            override suspend fun getById(id: Long): Photo? {
                readingPhoto?.await()
                return real.getById(id)
            }

            override suspend fun buildTrashRequest(ids: List<Long>): IntentSender {
                asked += ids
                val app = ApplicationProvider.getApplicationContext<Context>()
                return PendingIntent.getActivity(app, 0, Intent("trash"), PendingIntent.FLAG_IMMUTABLE).intentSender
            }
        }
    }

    /** 시스템이 묻는 창에서 누르는 답. null 이면 [reply] 할 때까지 창이 떠 있다. */
    private var answer: Int? = Activity.RESULT_OK
    private var reply: ((Int) -> Unit)? = null
    private val system =
        object : ActivityResultRegistryOwner {
            override val activityResultRegistry =
                object : ActivityResultRegistry() {
                    override fun <I, O> onLaunch(
                        requestCode: Int,
                        contract: ActivityResultContract<I, O>,
                        input: I,
                        options: ActivityOptionsCompat?,
                    ) {
                        val send: (Int) -> Unit = { answer ->
                            if (answer == Activity.RESULT_OK) source.mutate(asked.last()) { it.copy(isTrashed = true) }
                            dispatchResult(requestCode, answer, null)
                        }
                        answer?.let(send) ?: run { reply = send }
                    }
                }
        }
    private val settings = FakeGridSettings()
    private val zones = MutableStateFlow<ZoneId>(ZoneOffset.UTC)
    private val calendar by lazy {
        CalendarRepositoryImpl(room.db.photoIndexDao(), DefaultTimeProvider, zones, flowOf(Unit), flowOf(emptySet()))
    }
    private val albums by lazy { AlbumRepositoryImpl(source, room.db.albumDao(), DefaultTimeProvider, zones) }
    private var decoder = DrawnDecoder()

    /** 격자에 놓인 사진의 수. */
    private var gridCount = 0

    private fun open(day: Int) {
        showApp()
        // 처음에는 [grid] 가 놓인다. 읽은 목록으로 바뀌기 전에 누르면 다른 자리를 누를 수 있다.
        compose.waitUntil(5_000L) { source.reads > 0 && gridCount == source.visibleCount }
        compose.waitForIdle()
        val hasOthers = source.visibleCount > 1
        // 하루에 한 장이라 날마다 사진과 틈이 하나씩이다.
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(if (hasOthers) (28 - day) * 2 else 0)
        photoOf(day).performClick()
        waitForViewer()
        // 누른 사진이 먼저 오고, 목록이 오면 옆 사진도 읽는다.
        compose.waitUntil(5_000L) {
            decoder.read.any { it.first == day.toLong() } && (!hasOthers || decoder.read.any { it.first != day.toLong() })
        }
        compose.waitForIdle()
    }

    private fun showApp() {
        compose.setContent {
            GalleryTheme {
                GalleryApp(
                    photos = { viewedId, onOpen ->
                        val favoriteIds by favorites.favoriteIdsFlow().collectAsState(emptySet())
                        // 앱의 격자처럼 앞으로 올 때마다 다시 읽는다.
                        val photos by remember { repository.photosByDayFlow() }
                            .collectAsStateWithLifecycle(grid, minActiveState = Lifecycle.State.RESUMED)
                        SideEffect { gridCount = photos.days.sumOf { it.photos.size } }
                        GridContent(
                            state = GridUiState(GridItems(photos), favoriteIds = favoriteIds),
                            partialAccess = false,
                            onPickPhotos = {},
                            onOpenCamera = {},
                            onChooseDensity = { _, _ -> },
                            viewedId,
                            onOpen,
                        )
                    },
                    calendar = { onOpenDay -> TextButton({ onOpenDay(LocalDate.of(2026, 6, 20)) }) { Text("그날 열기") } },
                    day = { viewedId, onOpen, onBack ->
                        DayScreen(
                            viewedId,
                            onOpen,
                            onBack,
                            sheets = NoSheets,
                            viewModel = viewModel { DayViewModel(createSavedStateHandle(), calendar, favorites, settings) },
                            selectionViewModel =
                                viewModel {
                                    SelectionViewModel(createSavedStateHandle(), repository, favorites, NoTrash, hidden)
                                },
                        )
                    },
                    favorites = { viewedId, onOpen, onBack ->
                        FavoritesScreen(
                            viewedId,
                            onOpen,
                            onBack,
                            sheets = NoSheets,
                            viewModel = viewModel { FavoritesViewModel(repository, favorites, settings) },
                            selectionViewModel =
                                viewModel {
                                    SelectionViewModel(createSavedStateHandle(), repository, favorites, NoTrash, hidden)
                                },
                        )
                    },
                    trash = {},
                    map = { _, _ -> },
                    place = { _, _, _ -> },
                    albums = { _, _ -> },
                    album = { _, _, _ -> },
                    tag = { _, _, _ -> },
                    cover = {},
                    settings = { _, _, _ -> },
                    viewer = { onShow, onBack ->
                        CompositionLocalProvider(LocalActivityResultRegistryOwner provides system) {
                            ViewerScreen(
                                onShow,
                                onBack,
                                NoSheets,
                                viewModel {
                                    ViewerViewModel(
                                        saved = createSavedStateHandle(),
                                        photos = repository,
                                        favorites,
                                        calendar,
                                        albums,
                                        places = FakePlaces(),
                                        tags = NoTags,
                                        hidden,
                                        decoder,
                                    )
                                },
                            )
                        }
                    },
                )
            }
        }
    }

    private fun photoOf(day: Int): SemanticsNodeInteraction = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진")

    private val menu get() = compose.onNode(hasText("달력") and isSelectable())
    private val back get() = compose.onNodeWithContentDescription("뒤로")
    private val isSecure get() = compose.activity.window.attributes.flags and FLAG_SECURE != 0

    private val isStatusBarShown
        get() =
            compose.activity.window.decorView.rootWindowInsets
                .isVisible(WindowInsets.Type.statusBars())

    private fun waitForViewer() = compose.waitUntil(5_000L) { menu.runCatching { assertDoesNotExist() }.isSuccess }

    private fun waitForGrid() = compose.waitUntil(5_000L) { !isSecure && menu.isDisplayed() }

    /** 다른 앱이 지운 뒤 맞추기가 끝난 것과 같다. */
    private fun deleteElsewhere(day: Int) {
        source.delete(day.toLong())
        source.markChanged()
    }

    @Test
    fun `a photo opens over the menu and the screen can not be captured until it closes`() {
        open(day = 20)
        photoOf(20).assertIsDisplayed()
        isSecure shouldBe true

        back.performClick()
        waitForGrid()
        photoOf(20).assertIsDisplayed()
        isSecure shouldBe false
    }

    @Test
    fun `swiping goes through the photos in the order of the grid`() {
        open(day = 20)
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(19).assertIsDisplayed()
        photoOf(19).performTouchInput { swipeRight() }
        photoOf(20).performTouchInput { swipeRight() }
        photoOf(21).assertIsDisplayed()
    }

    @Test
    fun `the photo is read as big as the screen and the ones beside it smaller`() {
        open(day = 20)
        val screen =
            compose.activity.window.decorView
                .run { IntSize(width, height) }
        decoder.read shouldContain (20L to screen)
        decoder.read.filter { it.first != 20L }.toSet() shouldBe
            setOf(19L to IntSize(1024, 1024), 21L to IntSize(1024, 1024))
    }

    @Test
    fun `pictures that left the screen are let go at once`() {
        val given = CopyOnWriteArrayList<Pair<Long, Bitmap>>().also { decoder.given = it }
        open(day = 20)
        repeat(3) {
            compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        photoOf(17).assertIsDisplayed()
        given.filter { !it.second.isRecycled }.map { it.first }.sorted() shouldBe listOf(16L, 17L, 18L)
    }

    @Test
    fun `one tap hides the buttons and another brings them back`() {
        open(day = 20)
        isStatusBarShown shouldBe true
        photoOf(20).performTouchInput { click() }
        compose.mainClock.advanceTimeBy(1_000L)
        back.assertDoesNotExist()
        isStatusBarShown shouldBe false

        photoOf(20).performTouchInput { click() }
        compose.mainClock.advanceTimeBy(1_000L)
        back.assertIsDisplayed()
        isStatusBarShown shouldBe true
    }

    @Test
    fun `pulling down closes the photo`() {
        open(day = 20)
        photoOf(20).performTouchInput { swipeDown(startY = centerY) }
        waitForGrid()
        photoOf(20).assertIsDisplayed()
    }

    @Test
    fun `pulling down a little or pushing up does not close it`() {
        open(day = 20)
        photoOf(20).performTouchInput { swipeDown(startY = centerY, endY = centerY + 150f, durationMillis = 1_000L) }
        photoOf(20).performTouchInput { swipeUp() }
        compose.mainClock.advanceTimeBy(1_000L)
        compose.waitForIdle()
        isSecure shouldBe true
        back.assertIsDisplayed()
    }

    @Test
    fun `pulling down closes the photo even when it finishes loading meanwhile`() {
        val ready = Job()
        decoder.ready = ready
        open(day = 20)
        photoOf(20).performTouchInput {
            down(center)
            moveBy(Offset(0f, 200f))
            moveBy(Offset(0f, 200f))
        }
        ready.complete()
        compose.waitForIdle()
        photoOf(20).performTouchInput {
            moveBy(Offset(0f, 400f))
            up()
        }
        waitForGrid()
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `touching a photo on its way back does not leave it halfway`() {
        open(day = 20)
        compose.mainClock.autoAdvance = false
        photoOf(20).performTouchInput { swipeDown(startY = centerY, endY = centerY + 250f, durationMillis = 1_000L) }
        compose.mainClock.advanceTimeBy(50L)
        photoOf(20).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(600L)
        photoOf(20).performTouchInput { up() }
        compose.mainClock.autoAdvance = true
        // 띠와 단추를 숨기면 사진과 검은 곳만 남는다.
        photoOf(20).performTouchInput { click() }
        compose.waitUntil(5_000L) { !back.isDisplayed() }
        compose.waitForIdle()
        // 사진은 화면 한가운데에 놓이므로 위아래의 검은 곳이 같다.
        val pixels =
            compose.runOnIdle {
                val view = compose.activity.window.decorView
                createBitmap(view.width, view.height).also { view.draw(Canvas(it)) }
            }
        val lit = (0 until pixels.height).filter { Color(pixels[pixels.width / 2, it]).luminance() > 0.05f }
        lit.first() + lit.last() - pixels.height shouldBeInRange -6..6
    }

    @Test
    fun `the buttons come back when the photo is deleted while being pulled`() {
        open(day = 20)
        photoOf(20).performTouchInput {
            down(center)
            moveBy(Offset(0f, 100f))
            moveBy(Offset(0f, 100f))
        }
        deleteElsewhere(day = 20)
        compose.waitUntil(5_000L) { compose.onNodeWithText("더 이상 없는 사진이에요").isDisplayed() }
        compose.waitForIdle()
        back.assertIsDisplayed()
    }

    @Test
    fun `a zoomed photo is dragged instead of closed, and its original is read`() {
        open(day = 20)
        photoOf(20).performTouchInput { doubleClick() }
        compose.waitForIdle()
        val before = decoder.parts.last().area

        photoOf(20).performTouchInput { swipeDown(startY = centerY) }
        photoOf(20).performTouchInput { swipeLeft(startX = centerX + 100f, endX = centerX - 100f) }
        compose.waitForIdle()
        isSecure shouldBe true
        photoOf(20).assertIsDisplayed()
        decoder.parts
            .last()
            .area.left shouldBeGreaterThan before.left
    }

    @Test
    fun `a sharp part is let go when another replaces it`() {
        val given = CopyOnWriteArrayList<Pair<Long, Bitmap>>().also { decoder.given = it }
        open(day = 20)
        photoOf(20).performTouchInput { doubleClick() }
        compose.waitForIdle()
        photoOf(20).performTouchInput { swipeLeft(startX = centerX + 100f, endX = centerX - 100f) }
        compose.waitForIdle()
        (decoder.parts.size > 1) shouldBe true
        // 남는 것은 큰 그림과 마지막 조각이다.
        given.count { it.first == 20L && !it.second.isRecycled } shouldBe 2
        given.last().second.isRecycled shouldBe false
    }

    @Test
    fun `the original is not read before zooming`() {
        open(day = 20)
        decoder.parts.shouldBeEmpty()
    }

    @Test
    fun `a photo deleted by another app is told and lets the user go back`() {
        open(day = 20)
        deleteElsewhere(day = 20)
        compose.waitUntil(5_000L) { compose.onNodeWithText("더 이상 없는 사진이에요").isDisplayed() }
        compose.onNodeWithText("뒤로").performClick()
        waitForGrid()
    }

    private val star get() = compose.onNode(hasText("즐겨찾기") and isToggleable())
    private val strip get() = compose.onNodeWithContentDescription("앞뒤 사진")
    private val trash get() = compose.onNodeWithContentDescription("휴지통으로 보내기")

    @Test
    fun `the star tells whether the seen photo is a favorite and the grid shows it`() {
        open(day = 20)
        star.assertIsOff().performClick()
        compose.waitUntil(5_000L) { star.runCatching { assertIsOn() }.isSuccess }
        photoOf(20).performTouchInput { swipeLeft() }
        star.assertIsOff()

        back.performClick()
        waitForGrid()
        compose.onNodeWithContentDescription("2026년 6월 20일 사진, 즐겨찾기").assertIsDisplayed()
        photoOf(19).assertIsDisplayed()
    }

    @Test
    fun `touching a photo in the strip goes to it`() {
        open(day = 20)
        strip.assert(hasStateDescription("2026년 6월 20일 사진"))
        strip.performTouchInput { click(center + Offset(50.dp.toPx() + 36.dp.toPx(), 0f)) }
        compose.waitForIdle()
        photoOf(18).assertIsDisplayed()
        strip.assert(hasStateDescription("2026년 6월 18일 사진"))

        strip.performTouchInput { click(center - Offset(50.dp.toPx(), 0f)) }
        compose.waitForIdle()
        photoOf(19).assertIsDisplayed()
    }

    @Test
    fun `dragging the strip passes photos by, and only the one it stops at is read as big as the screen`() {
        open(day = 20)
        val before = decoder.read.toList()
        dragStrip(photos = -5)
        photoOf(15).assertIsDisplayed()
        strip.assert(hasStateDescription("2026년 6월 15일 사진"))
        (decoder.read - before.toSet()).filter { it.second != IntSize(1024, 1024) }.map { it.first } shouldBe listOf(15L)

        dragStrip(photos = 30)
        photoOf(28).assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "+ar-rEG-ldrtl")
    fun `the strip follows the reading direction`() {
        val pages = ViewerPages.of(ZoneOffset.UTC, grid.days.flatMap { it.photos }, currentId = 20L, old = null)
        var shown = 0L
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(pages, today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown = true,
                    noViewerActions(onShow = { shown = it }),
                    NoSheets,
                )
            }
        }
        val strip = compose.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
        strip.performTouchInput { click(center - Offset(50.dp.toPx(), 0f)) }
        compose.runOnIdle { shown shouldBe 19L }
        dragStrip(photos = 5, strip)
        compose.runOnIdle { shown shouldBe 14L }
    }

    @Test
    fun `a screen reader moves through the photos with the strip`() {
        open(day = 20)
        strip.performSemanticsAction(SemanticsActions.SetProgress) { it(10f) }
        compose.waitForIdle()
        photoOf(18).assertIsDisplayed()
    }

    private fun stripOf(vararg days: Int): ViewerPages {
        val photos =
            grid.days
                .flatMap { it.photos }
                .filter { it.mediaStoreId in days.map(Int::toLong) }
        return ViewerPages.of(ZoneOffset.UTC, photos, currentId = 20L, old = null)
    }

    @Test
    fun `hiding the buttons while the strip is dragged does not leave the photo halfway`() {
        var barsShown by mutableStateOf(true)
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(stripOf(21, 20, 19), today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown,
                    noViewerActions(),
                    NoSheets,
                )
            }
        }
        strip.performTouchInput {
            down(center)
            moveBy(Offset(-viewConfiguration.touchSlop, 0f))
            moveBy(Offset(-36.dp.toPx() * 0.4f, 0f))
        }
        compose.waitForIdle()
        photoOf(20).getUnclippedBoundsInRoot().left shouldBeLessThan (-50).dp

        barsShown = false
        compose.waitForIdle()
        strip.assertDoesNotExist()
        photoOf(20).getUnclippedBoundsInRoot().left shouldBe 0.dp
    }

    @Test
    fun `photos added while the strip is dragged do not move the seen photo`() {
        var pages by mutableStateOf(stripOf(20, 19, 18, 17))
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(pages, today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown = true,
                    noViewerActions(),
                    NoSheets,
                )
            }
        }
        strip.performTouchInput {
            down(center)
            moveBy(Offset(-viewConfiguration.touchSlop, 0f))
            moveBy(Offset(-36.dp.toPx() * 0.9f, 0f))
        }
        pages = stripOf(24, 23, 22, 21, 20, 19, 18, 17)
        compose.waitForIdle()
        strip.performTouchInput {
            moveBy(Offset(-36.dp.toPx() * 0.1f, 0f))
            advanceEventTime(500L)
            up()
        }
        compose.waitForIdle()
        strip.assert(hasStateDescription("2026년 6월 19일 사진"))
    }

    /** 두 장이면 낭독기는 범위의 20분의 1 만큼만 올리고 내린다. */
    @Test
    fun `a screen reader moves between two photos`() {
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(stripOf(20, 19), today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown = true,
                    noViewerActions(),
                    NoSheets,
                )
            }
        }
        for ((to, day) in listOf(0.05f to 19, 0.95f to 20)) {
            strip.performSemanticsAction(SemanticsActions.SetProgress) { it(to) }
            compose.waitForIdle()
            strip.assert(hasStateDescription("2026년 6월 ${day}일 사진"))
        }
    }

    /** 멈춘 뒤에 손을 떼어 미끄러지지 않는다. */
    private fun dragStrip(
        photos: Int,
        strip: SemanticsNodeInteraction = this.strip,
    ) {
        strip.performTouchInput {
            down(center)
            // 처음 움직인 만큼은 끌기인지 가리는 데 쓰인다.
            moveBy(Offset(viewConfiguration.touchSlop * photos.sign, 0f))
            repeat(10) { moveBy(Offset(36.dp.toPx() * photos / 10, 0f)) }
            advanceEventTime(500L)
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun `the seen photo is trashed, gives way to the next one, and is not in the grid`() {
        open(day = 21)
        photoOf(21).performTouchInput { swipeLeft() }
        trash.performClick()
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }
        asked shouldBe listOf(20L)
        photoOf(19).performTouchInput { swipeRight() }
        photoOf(21).assertIsDisplayed()
        compose.onNodeWithText("더 이상 없는 사진이에요").assertDoesNotExist()

        back.performClick()
        waitForGrid()
        compose.waitUntil(5_000L) { photoOf(20).runCatching { assertDoesNotExist() }.isSuccess }
        photoOf(21).assertIsDisplayed()
    }

    @Test
    fun `the viewer takes the list the grid has instead of reading it again`() {
        // 앱에서는 뒤에 있는 격자가 쥐고 있다.
        val held = runBlocking { repository.photosByDayFlow().first() }
        open(day = 20)
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(19).assertIsDisplayed()
        // 위에서 한 번, 격자가 한 번.
        source.reads shouldBe 2
        held.days.size shouldBe 28
    }

    @Test
    fun `photos no longer picked are left out when the viewer comes back to the front`() {
        open(day = 20)
        pickOtherPhotos(18L, 20L)
        compose.waitUntil(5_000L) { photoOf(19).runCatching { assertDoesNotExist() }.isSuccess }

        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(18).assertIsDisplayed()
    }

    @Test
    fun `a photo turned to before the new list comes without it is told instead of turning back`() {
        open(day = 20)
        val before = source.reads
        readingFavorites = CompletableDeferred()
        pickOtherPhotos(18L, 20L)
        compose.waitUntil(5_000L) { source.reads > before }
        compose.waitForIdle()
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(19).assertIsDisplayed()

        readingFavorites!!.complete(Unit)

        compose.waitUntil(5_000L) { compose.onNodeWithText("더 이상 없는 사진이에요").isDisplayed() }
        compose.onRoot().performTouchInput { swipeLeft() }
        photoOf(18).assertIsDisplayed()
    }

    @Test
    fun `a photo turned to while the one before it is looked for in another folder stays`() {
        val saved = SavedStateHandle(mapOf("photoId" to 20L, "from" to OpenedFrom.SystemAlbum, "key" to "1"))
        val viewModel =
            ViewerViewModel(saved, photos = repository, favorites, calendar, albums, places = FakePlaces(), tags = NoTags, hidden, decoder)
        compose.setContent { ViewerScreen(onShow = {}, onBack = {}, NoSheets, viewModel) }
        compose.waitUntil(5_000L) { photoOf(19).runCatching { assertExists() }.isSuccess }
        readingPhoto = CompletableDeferred()
        val before = source.reads
        source.mutate(20L) { it.copy(bucketId = 2L) }
        source.markChanged()
        compose.waitUntil(5_000L) { source.reads > before }
        compose.waitForIdle()
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(19).assertIsDisplayed()

        readingPhoto!!.complete(Unit)

        compose.waitUntil(5_000L) { photoOf(20).runCatching { assertDoesNotExist() }.isSuccess }
        photoOf(19).assertIsDisplayed()
    }

    /** 앱을 떠나 고른 사진을 [ids] 로 바꾸고 돌아온다. 고른 사진을 바꾸면 알림이 오지 않는다. */
    private fun pickOtherPhotos(vararg ids: Long) {
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        source.allowOnly(*ids)
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
    }

    @Test
    fun `pressing trash twice asks once`() {
        answer = null
        open(day = 20)
        trash.performClick()
        trash.performClick()
        compose.waitUntil(5_000L) { reply != null }
        compose.waitForIdle()
        asked shouldBe listOf(20L)
        compose.runOnIdle { reply!!(Activity.RESULT_OK) }
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }
        compose.waitForIdle()

        trash.performClick()
        compose.waitUntil(5_000L) { asked == listOf(20L, 19L) }
    }

    @Test
    fun `the change of the trashed photo coming before the answer does not say it is gone`() {
        askThenDelete(day = 20)
        compose.runOnIdle { reply!!(Activity.RESULT_OK) }
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }
    }

    @Test
    fun `a photo deleted by another app while asking is told after refusing`() {
        askThenDelete(day = 20)
        compose.runOnIdle { reply!!(Activity.RESULT_CANCELED) }
        compose.waitUntil(5_000L) { compose.onNodeWithText("더 이상 없는 사진이에요").isDisplayed() }
    }

    @Test
    fun `the next photo comes even when the app was killed while asking`() {
        val saved = SavedStateHandle(mapOf("photoId" to 20L))

        fun viewer() =
            ViewerViewModel(saved, photos = repository, favorites, calendar, albums, places = FakePlaces(), tags = NoTags, hidden, decoder)
        var viewer by mutableStateOf(viewer())
        compose.setContent { GalleryTheme { key(viewer) { ViewerScreen(onShow = {}, onBack = {}, NoSheets, viewer) } } }
        compose.waitUntil(5_000L) { source.reads > 0 && photoOf(20).isDisplayed() }
        compose.waitForIdle()
        runBlocking { viewer.askToTrash(20L) }

        viewer = viewer()
        source.delete(20L)
        compose.waitForIdle()
        viewer.onTrashAnswer(allowed = true)
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }
    }

    private fun askThenDelete(day: Int) {
        answer = null
        open(day)
        trash.performClick()
        compose.waitUntil(5_000L) { reply != null }
        val before = source.reads
        deleteElsewhere(day)
        compose.waitUntil(5_000L) { source.reads > before }
        compose.waitForIdle()
        photoOf(day).assertIsDisplayed()
    }

    @Test
    fun `refusing to trash keeps the photo and says so`() {
        answer = Activity.RESULT_CANCELED
        open(day = 20)
        trash.performClick()
        compose.waitUntil(5_000L) { compose.onNodeWithText("휴지통으로 보내지 않았어요").isDisplayed() }
        photoOf(20).assertIsDisplayed()
        // 취소한 뒤에 다른 앱이 지우면 그것은 알려야 한다.
        deleteElsewhere(day = 20)
        compose.waitUntil(5_000L) { compose.onNodeWithText("더 이상 없는 사진이에요").isDisplayed() }
        trash.assertDoesNotExist()
        star.assertDoesNotExist()
    }

    @Test
    fun `trashing the only photo goes back to the grid`() {
        for (day in 1L..28L) if (day != 20L) source.delete(day)
        open(day = 20)
        trash.performClick()
        waitForGrid()
    }

    @Test
    fun `sharing and the info are about the seen photo`() {
        open(day = 20)
        photoOf(20).performTouchInput { swipeLeft() }
        compose.onNodeWithContentDescription("공유").performClick()
        val started = shadowOf(compose.activity)
        compose.waitUntil(5_000L) { started.peekNextStartedActivity() != null }
        val sent = started.nextStartedActivity.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
        sent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe photo(19L).contentUri

        compose.onNodeWithContentDescription("정보").performClick()
        compose.waitUntil(5_000L) { compose.onNodeWithText("IMG_19.jpg").isDisplayed() }
        compose.onNodeWithText("1080 × 1920", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Camera").assertIsDisplayed()
    }

    @Test
    fun `the last seen photo opens again after the app was killed`() {
        val saved = SavedStateHandle(mapOf("photoId" to 20L))
        ViewerViewModel(saved, photos = repository, favorites, calendar, albums, places = FakePlaces(), tags = NoTags, hidden, decoder)
            .onShow(19L)
        compose.setContent {
            ViewerScreen(
                onShow = {},
                onBack = {},
                NoSheets,
                remember {
                    ViewerViewModel(
                        saved,
                        photos = repository,
                        favorites,
                        calendar,
                        albums,
                        places = FakePlaces(),
                        tags = NoTags,
                        hidden,
                        decoder,
                    )
                },
            )
        }
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }
    }

    @Test
    fun `a photo deleted while the app was dead is told instead of showing another`() {
        fun pages(
            ids: List<Long>,
            current: Long,
        ) = ViewerPages.of(ZoneOffset.UTC, ids.map { GridPhoto(it, dateTakenUtc = 0L, dateModifiedUtc = 0L) }, current, old = null)
        var pages = pages(listOf(5, 4, 3, 2, 1), current = 3)
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(pages, today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown = true,
                    noViewerActions(),
                    NoSheets,
                )
            }
        }
        compose.waitForIdle()

        pages = pages(listOf(5, 4, 2, 1), current = 3)
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("더 이상 없는 사진이에요").assertIsDisplayed()
    }

    /** 되살아난 앱은 보던 한 장부터 보이고 나머지를 읽는다. */
    @Test
    fun `a zoomed photo stays zoomed when the photos around it change`() {
        fun pages(ids: List<Long>) =
            ViewerPages.of(ZoneOffset.UTC, ids.map { GridPhoto(it, dateTakenUtc = 0L, dateModifiedUtc = 0L) }, currentId = 20L, old = null)
        var pages by mutableStateOf(pages(listOf(20L)))
        compose.setContent {
            GalleryTheme {
                ViewerContent(
                    ViewerUiState(pages, today = LocalDate.of(2026, 6, 28)),
                    decoder,
                    barsShown = true,
                    noViewerActions(),
                    NoSheets,
                )
            }
        }
        compose.waitForIdle()
        compose.onRoot().performTouchInput { doubleClick(center) }
        compose.waitForIdle()

        for ((newest, drag) in listOf(2_000L to -100f, 2_001L to 100f, 21L to -100f, 20L to 100f)) {
            pages = pages((newest downTo 1L).toList())
            compose.waitForIdle()
            decoder.read shouldNotContain (20L to IntSize(1024, 1024))
            val before = decoder.parts.last().area
            compose.onRoot().performTouchInput {
                down(center)
                repeat(2) { moveBy(Offset(drag, 0f)) }
                up()
            }
            compose.waitForIdle()
            decoder.parts
                .last()
                .area.left shouldNotBe before.left
        }
    }

    @Test
    fun `a photo deleted beside the seen one just leaves`() {
        open(day = 20)
        val before = source.reads
        deleteElsewhere(day = 19)
        compose.waitUntil(5_000L) { source.reads > before }
        compose.waitForIdle()
        photoOf(20).assertIsDisplayed()
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(18).assertIsDisplayed()
    }

    @Test
    fun `a photo that can not be read is tried once`() {
        decoder = DrawnDecoder(broken = setOf(19L))
        open(day = 20)
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(19).assertIsDisplayed()
        photoOf(19).performTouchInput { swipeLeft() }
        photoOf(18).performTouchInput { swipeRight() }
        photoOf(19).assertIsDisplayed()
        decoder.read.count { it.first == 19L } shouldBe 1
    }

    @Test
    fun `going back shows the last seen photo in the grid`() {
        open(day = 28)
        for (day in 28 downTo 2) photoOf(day).performTouchInput { swipeLeft() }
        photoOf(1).assertIsDisplayed()
        back.performClick()
        waitForGrid()
        photoOf(1).assertIsDisplayed()
    }

    @Test
    fun `going back shows the last seen photo even after back was previewed and given up`() {
        open(day = 28)
        val dispatcher = compose.activity.onBackPressedDispatcher
        compose.runOnUiThread { dispatcher.dispatchOnBackStarted(backGesture(0f)) }
        compose.runOnUiThread { dispatcher.dispatchOnBackProgressed(backGesture(0.5f)) }
        compose.waitUntil(5_000L) { menu.isDisplayed() }
        compose.waitForIdle()
        compose.runOnUiThread { dispatcher.dispatchOnBackCancelled() }
        waitForViewer()

        for (day in 28 downTo 2) photoOf(day).performTouchInput { swipeLeft() }
        photoOf(1).assertIsDisplayed()
        back.performClick()
        waitForGrid()
        photoOf(1).assertIsDisplayed()
    }

    @Test
    fun `a photo opened from a day moves only within that day, and going back returns to the day`() {
        val noon = Instant.parse("2026-06-20T12:00:00Z").toEpochMilli()
        // 19일과 21일의 사진은 앞뒤에 있고, 20일에는 두 장이 있다.
        runBlocking {
            room.db.photoIndexDao().upsertAll(
                listOf(19L to noon - DAY, 20L to noon, 120L to noon - 1_000L, 21L to noon + DAY).map { (id, taken) ->
                    PhotoIndexEntity(id, taken, 1L, 1L)
                },
            )
        }
        showApp()
        menu.performClick()
        compose.onNodeWithText("그날 열기").performClick()
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("2026년 6월 20일 사진").fetchSemanticsNodes().size == 2 }
        compose.onAllNodesWithContentDescription("2026년 6월 20일 사진").onFirst().performClick()
        waitForViewer()
        compose.waitUntil(5_000L) { decoder.read.any { it.first == 120L } }

        repeat(3) {
            compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        repeat(3) {
            compose.onRoot().performTouchInput { swipeRight() }
            compose.waitForIdle()
        }

        decoder.read.map { it.first }.toSet() shouldBe setOf(20L, 120L)
        back.performClick()
        waitForGrid()
        compose.onNodeWithText("2026년 6월 20일").assertIsDisplayed()
    }

    @Test
    fun `a photo trashed in the viewer is not in the day it was opened from, though the index still has it`() {
        val noon = Instant.parse("2026-06-20T12:00:00Z").toEpochMilli()
        runBlocking { room.db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(20L, noon, 1L, 1L), PhotoIndexEntity(19L, noon, 1L, 1L))) }
        showApp()
        menu.performClick()
        compose.onNodeWithText("그날 열기").performClick()
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("2026년 6월 20일 사진").fetchSemanticsNodes().size == 2 }
        compose.onAllNodesWithContentDescription("2026년 6월 20일 사진").onFirst().performClick()
        waitForViewer()
        compose.waitUntil(5_000L) { trash.isDisplayed() }
        trash.performClick()
        compose.waitUntil(5_000L) { asked == listOf(20L) }
        compose.waitForIdle()

        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        back.performClick()
        waitForGrid()
        compose.waitForIdle()
        compose.onAllNodesWithContentDescription("2026년 6월 20일 사진").fetchSemanticsNodes().size shouldBe 1
    }

    private fun openFromFavorites(
        day: Int,
        vararg starred: Long,
    ) {
        runBlocking { favorites.addAll(starred.toList()) }
        showApp()
        compose.onNode(hasContentDescription("더보기") and isSelectable()).performClick()
        compose.onNode(hasText("즐겨찾기") and hasClickAction()).performClick()
        compose.waitUntil(5_000L) { favoriteOf(day).isDisplayed() }
        compose.waitForIdle()
        favoriteOf(day).performClick()
        waitForViewer()
        compose.waitUntil(5_000L) { decoder.read.size > 1 }
        compose.waitForIdle()
    }

    private fun favoriteOf(day: Int) = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진, 즐겨찾기")

    @Test
    fun `a photo opened from the favorites moves only among them, and one whose star was taken stays until it closes`() {
        openFromFavorites(day = 20, 25L, 20L, 3L)
        photoOf(20).performTouchInput { swipeLeft() }
        photoOf(3).assertIsDisplayed()
        photoOf(3).performTouchInput { swipeRight() }

        star.assertIsOn().performClick()
        compose.waitUntil(5_000L) { star.runCatching { assertIsOff() }.isSuccess }
        photoOf(20).performTouchInput { swipeRight() }
        photoOf(25).assertIsDisplayed()
        photoOf(25).performTouchInput { swipeLeft() }
        photoOf(20).assertIsDisplayed()
        decoder.read.map { it.first }.toSet() shouldBe setOf(25L, 20L, 3L)

        back.performClick()
        waitForGrid()
        compose.waitForIdle()
        favoriteOf(25).assertIsDisplayed()
        favoriteOf(20).assertDoesNotExist()
    }

    @Test
    fun `the star can be given back even after the app was killed`() {
        runBlocking { favorites.addAll(listOf(20L, 3L)) }
        val saved = SavedStateHandle(mapOf("photoId" to 20L, "from" to OpenedFrom.Favorites))

        fun viewer() =
            ViewerViewModel(saved, photos = repository, favorites, calendar, albums, places = FakePlaces(), tags = NoTags, hidden, decoder)
        viewer().run {
            setFavorite(20L, isFavorite = false)
            onShow(3L)
        }

        compose.setContent { GalleryTheme { ViewerScreen(onShow = {}, onBack = {}, NoSheets, remember { viewer() }) } }
        compose.waitUntil(5_000L) { decoder.read.any { it.first == 20L } }
        photoOf(3).performTouchInput { swipeRight() }
        photoOf(20).assertIsDisplayed()
        star.assertIsOff()
    }

    @Test
    fun `a trashed photo that was restored elsewhere is seen again without closing the viewer`() {
        open(day = 20)
        trash.performClick()
        compose.waitUntil(5_000L) { photoOf(19).isDisplayed() }

        source.mutate(20L) { it.copy(isTrashed = false) }
        val before = source.reads
        source.markChanged()
        compose.waitUntil(5_000L) { source.reads > before }
        compose.waitForIdle()

        photoOf(19).performTouchInput { swipeRight() }
        photoOf(20).assertIsDisplayed()
    }

    @Test
    fun `trashing the only photo of a day closes the viewer`() {
        runBlocking {
            room.db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(20L, Instant.parse("2026-06-20T12:00:00Z").toEpochMilli(), 1L, 1L)))
        }
        showApp()
        menu.performClick()
        compose.onNodeWithText("그날 열기").performClick()
        compose.waitUntil(5_000L) { photoOf(20).isDisplayed() }
        photoOf(20).performClick()
        waitForViewer()
        compose.waitUntil(5_000L) { trash.isDisplayed() }
        trash.performClick()
        waitForGrid()
        compose.onNodeWithText("2026년 6월 20일").assertIsDisplayed()
        asked shouldBe listOf(20L)
    }

    @Test
    fun `a photo that moves to another day with the time zone is still there`() {
        val evening = Instant.parse("2026-06-20T20:00:00Z").toEpochMilli()
        runBlocking { room.db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(20L, evening, 1L, 1L))) }
        val saved = SavedStateHandle(mapOf("photoId" to 20L, "from" to OpenedFrom.Day, "key" to "2026-06-20"))
        val viewModel =
            ViewerViewModel(saved, photos = repository, favorites, calendar, albums, places = FakePlaces(), tags = NoTags, hidden, decoder)
        compose.setContent { ViewerScreen(onShow = {}, onBack = {}, NoSheets, viewModel) }
        compose.waitUntil(5_000L) { photoOf(20).isDisplayed() }

        zones.value = ZoneId.of("Asia/Seoul")

        compose.waitUntil(5_000L) {
            viewModel.state.value
                ?.pages
                ?.zone == zones.value
        }
        compose.waitForIdle()
        compose.onNodeWithText("더 이상 없는 사진이에요").assertDoesNotExist()
        viewModel.state.value
            ?.pages
            ?.pages
            ?.single()
            ?.photo
            ?.mediaStoreId shouldBe 20L
    }

    private companion object {
        const val DAY = 86_400_000L
    }
}
