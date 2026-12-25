package com.zerokoo.gallery.feature.grid

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Looper
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.filter
import com.zerokoo.gallery.data.model.photoUri
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakeSystemDialog
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoAlbumPicker
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.photosByDay
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.YearMonth
import java.time.ZoneOffset

/** 2026년 6월에 하루 한 장씩 있고, 번호가 날짜다. 하루가 한 줄이다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class SelectionTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private var grid = photosByDay(YearMonth.of(2026, 6) to 28)
    private var items by mutableStateOf(GridItems(grid))
    private val source by lazy {
        FakeMediaStorePhotoSource().apply {
            setPhotos(
                grid.days
                    .flatMap { it.photos }
                    .map { photo(it.mediaStoreId) },
            )
        }
    }
    private val hidden by lazy { HiddenPhotos(source) }
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private val system = FakeSystemDialog { compose }
    private val repository by lazy {
        val real = PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
        object : PhotoRepository by real {
            override suspend fun buildTrashRequest(ids: List<Long>) = system.request("trash", ids)
        }
    }

    private val asked get() = system.asked

    private fun waitToBeAsked() = system.waitToBeAsked()

    private fun answer(result: Int) = system.answer(result)

    private var saved = SavedStateHandle()
    private lateinit var viewModel: SelectionViewModel
    private var opened: Long? = null
    private var process by mutableIntStateOf(0)

    private fun show(around: @Composable (photos: @Composable () -> Unit) -> Unit = { it() }) {
        compose.setContent {
            key(process) {
                viewModel = remember { SelectionViewModel(saved, repository, favorites, NoTrash, hidden) }
                val favoriteIds by favorites.favoriteIdsFlow().collectAsState(emptySet())
                val state = GridUiState(items, favoriteIds = favoriteIds)
                val snackbar = rememberScreenSnackbar()
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides system) {
                    GalleryTheme {
                        around {
                            GridContent(
                                state,
                                partialAccess = false,
                                onPickPhotos = {},
                                onOpenCamera = {},
                                onChooseDensity = { _, _ -> },
                                onOpen = { opened = it },
                                snackbar = snackbar.host,
                                selection = rememberPhotoSelection(viewModel, state, snackbar, NoAlbumPicker),
                            )
                        }
                    }
                }
            }
        }
        compose.waitForIdle()
    }

    /** 앱이 끝났다 되살아난다. 남는 것은 Bundle 에 든 것뿐이다. */
    @Suppress("RestrictedApi") // 공개된 길로 상태를 담고 되살리려면 가짜 SavedStateRegistryOwner 를 만들어야 한다.
    private fun restart() {
        val bundle = saved.savedStateProvider().saveState()
        saved = SavedStateHandle.createHandle(bundle, null)
        process++
        compose.waitForIdle()
    }

    private fun photoOf(day: Int): SemanticsNodeInteraction = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진", substring = true)

    private fun button(name: String) = compose.onNode((hasText(name) or hasContentDescription(name)) and hasClickAction())

    private fun longPress(day: Int) = photoOf(day).performTouchInput { longClick() }

    private fun waitForText(text: String) = compose.waitUntil(5_000L) { compose.onNodeWithText(text).isDisplayed() }

    @Test
    fun `long press starts, a tap adds or removes, and back ends it`() {
        show()
        longPress(28)
        compose.onNodeWithText("1장 고름").assertExists()

        photoOf(25).performClick()
        compose.onNodeWithText("2장 고름").assertExists()
        photoOf(28).performClick()
        compose.onNodeWithText("1장 고름").assertExists()
        opened shouldBe null

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("6월").assertExists()
        photoOf(28).performClick()
        opened shouldBe 28L
    }

    @Test
    fun `the menu gives its place to the buttons while selecting, and comes back`() {
        show { photos -> PlaceholderApp(photos = photos) }
        val calendar = compose.onNode(hasText("달력") and isSelectable())
        calendar.assertIsDisplayed()

        longPress(28)
        calendar.assertDoesNotExist()
        button("휴지통으로 보내기").assertIsDisplayed()

        button("고르기 끝내기").performClick()
        calendar.assertIsDisplayed()
        button("휴지통으로 보내기").assertDoesNotExist()
    }

    @Test
    fun `taking the last photo out ends it`() {
        show()
        longPress(28)
        photoOf(28).performClick()
        compose.onNodeWithText("6월").assertExists()
    }

    @Test
    fun `the button starts with nothing selected, even after the app was ended, and back ends it`() {
        show()
        compose.onNodeWithText("고르기").performClick()
        compose.onNodeWithText("0장 고름").assertExists()
        button("휴지통으로 보내기").assertDoesNotExist()
        photoOf(28).assertIsNotSelected()

        restart()
        compose.onNodeWithText("0장 고름").assertExists()
        photoOf(28).performClick()
        compose.onNodeWithText("1장 고름").assertExists()
        opened shouldBe null

        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("고르기").performClick()
        compose.onNodeWithText("0장 고름").assertExists()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithText("6월").assertExists()
    }

    @Test
    fun `starting with nothing selected ends when there is nothing left to select`() {
        show()
        compose.onNodeWithText("고르기").performClick()
        val before = items
        items = GridItems(photosByDay())
        compose.waitForIdle()
        items = before
        compose.waitForIdle()
        compose.onNodeWithText("고르기").assertExists()
    }

    @Test
    fun `the screen reader hears whether each photo is selected, only while selecting`() {
        show()
        (SemanticsProperties.Selected in photoOf(28).fetchSemanticsNode().config) shouldBe false

        photoOf(28).performSemanticsAction(SemanticsActions.OnLongClick)

        photoOf(28).assertIsSelected()
        photoOf(27).assertIsNotSelected()
    }

    @Test
    fun `selecting with the screen reader does not turn the next scroll into a drag`() {
        show()
        photoOf(28).performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, -60f)) }
            up()
        }
        compose.onNodeWithText("1장 고름").assertExists()
    }

    private fun centerOf(day: Int) = photoOf(day).fetchSemanticsNode().boundsInRoot.center

    private val gridTop get() =
        compose
            .onNode(hasScrollToIndexAction())
            .fetchSemanticsNode()
            .boundsInRoot.topLeft

    @Test
    fun `dragging after a long press selects everything between, and dragging back lets go of it`() {
        show()
        longPress(22)
        val (from, far, near) = listOf(28, 24, 27).map { centerOf(it) - gridTop }
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(from)
            advanceEventTime(1_000L)
            moveTo(far)
        }
        compose.onNodeWithText("6장 고름").assertExists()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            moveTo(near)
            up()
        }
        compose.onNodeWithText("3장 고름").assertExists()
        for (day in listOf(28, 27, 22)) photoOf(day).assertIsSelected()
    }

    @Test
    fun `holding the drag at the edge scrolls on until the last photo`() {
        grid = photosByDay(YearMonth.of(2026, 6) to 90, perDay = 90)
        items = GridItems(grid)
        show()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(Offset(200f, 300f))
            advanceEventTime(1_000L)
            moveTo(Offset(right - 100f, bottom - 1f))
        }
        compose.waitForIdle()
        compose.onNode(hasScrollToIndexAction()).performTouchInput { up() }
        compose.onNodeWithText("90장 고름").assertExists()
    }

    @Test
    fun `a pinch does not select, and swiping does not either`() {
        show()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            pinch(
                center - Offset(0f, 200f),
                center - Offset(0f, 300f),
                center + Offset(0f, 200f),
                center + Offset(0f, 300f),
                durationMillis = 1_500L,
            )
        }
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(center)
            repeat(20) { moveBy(Offset(0f, -30f), delayMillis = 60L) }
            up()
        }
        compose.waitForIdle()
        viewModel.state.value.ids shouldBe emptySet()
    }

    @Test
    fun `the selection is there after the app was ended and came back`() {
        show()
        longPress(28)
        photoOf(26).performClick()

        restart()

        compose.onNodeWithText("2장 고름").assertExists()
        photoOf(26).assertIsSelected()
        photoOf(27).assertIsNotSelected()
    }

    @Test
    fun `a photo deleted by another app is not counted nor sent`() {
        show()
        longPress(28)
        photoOf(27).performClick()
        items = GridItems(grid.filter { it.mediaStoreId != 28L })
        compose.onNodeWithText("1장 고름").assertExists()

        button("휴지통으로 보내기").performClick()
        waitToBeAsked()
        asked shouldBe listOf("trash" to listOf(27L))
    }

    @Test
    fun `the star is given to all of them, and taken away only when all have it`() {
        runBlocking { favorites.add(28L) }
        show()
        longPress(28)
        photoOf(27).performClick()

        button("즐겨찾기").assertIsOff().performClick()
        compose.waitUntil(5_000L) { runCatching { button("즐겨찾기").assertIsOn() }.isSuccess }
        photoOf(27).assertExists()
        compose.onNodeWithContentDescription("2026년 6월 27일 사진, 즐겨찾기").assertExists()

        button("즐겨찾기").performClick()
        compose.waitUntil(5_000L) { runCatching { button("즐겨찾기").assertIsOff() }.isSuccess }
        compose.onNodeWithContentDescription("2026년 6월 28일 사진").assertExists()
        compose.onNodeWithText("2장 고름").assertExists()
    }

    private fun shared(): Intent {
        var chooser: Intent? = null
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            chooser = shadowOf(compose.activity).nextStartedActivity
            chooser != null
        }
        return chooser!!.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)!!
    }

    @Test
    fun `every selected photo is shared`() {
        show()
        longPress(28)
        button("공유").performClick()
        shared().getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe photoUri(28)

        photoOf(27).performClick()
        button("공유").performClick()
        shared().getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java) shouldBe listOf(photoUri(28), photoUri(27))
        compose.onNodeWithText("2장 고름").assertExists()
    }

    @Test
    fun `more than can be handed over at once is not shared, and says how many can be`() {
        grid = photosByDay(YearMonth.of(2026, 6) to 501, perDay = 501)
        items = GridItems(grid)
        show()
        compose.runOnUiThread { viewModel.select((1L..501L).toSet()) }
        button("공유").performClick()
        waitForText("한 번에 500장까지 공유할 수 있어요")
        shadowOf(compose.activity).nextStartedActivity shouldBe null
    }

    @Test
    fun `sending to the trash ends the selection without a word`() {
        show()
        longPress(28)
        photoOf(27).performClick()
        button("휴지통으로 보내기").performClick()
        answer(Activity.RESULT_OK)

        asked shouldBe listOf("trash" to listOf(28L, 27L))
        compose.onNodeWithText("6월").assertExists()
        compose.onNodeWithText("않았어요", substring = true).assertDoesNotExist()
    }

    @Test
    fun `what was sent is gone at once though the list still has it, and is seen again when it was restored`() {
        show()
        longPress(28)
        button("휴지통으로 보내기").performClick()
        answer(Activity.RESULT_OK)
        photoOf(28).assertDoesNotExist()
        photoOf(27).assertExists()

        source.mutate(28L) { it.copy(isTrashed = true) }
        source.markChanged()
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        compose.waitForIdle()
        photoOf(28).assertDoesNotExist()

        source.mutate(28L) { it.copy(isTrashed = false) }
        source.markChanged()
        compose.waitForIdle()
        photoOf(28).assertExists()
    }

    @Test
    fun `refusing changes nothing and says so, and it can be asked again`() {
        show { photos -> PlaceholderApp(photos = photos) }
        longPress(28)
        button("휴지통으로 보내기").performClick()
        answer(Activity.RESULT_CANCELED)

        waitForText("휴지통으로 보내지 않았어요")
        photoOf(28).assertIsSelected()

        button("휴지통으로 보내기").performClick()
        answer(Activity.RESULT_OK)
        compose.onNodeWithText("6월").assertExists()
    }

    private fun selectMany(count: Int) {
        grid = photosByDay(YearMonth.of(2026, 6) to count, perDay = count)
        items = GridItems(grid)
        show()
        compose.runOnUiThread { viewModel.select((count.toLong() downTo 1L).toSet()) }
        compose.waitForIdle()
    }

    @Test
    fun `more than one request can hold are asked in turn, each after the answer to the one before`() {
        selectMany(4_100)
        button("휴지통으로 보내기").performClick()
        waitToBeAsked()
        asked.map { it.second.size } shouldBe listOf(2_000)

        answer(Activity.RESULT_OK)
        answer(Activity.RESULT_OK)
        answer(Activity.RESULT_OK)

        asked.map { it.second.size } shouldBe listOf(2_000, 2_000, 100)
        asked.flatMap { it.second }.toSet() shouldBe (1L..4_100L).toSet()
        viewModel.state.value.ids shouldBe emptySet()
    }

    @Test
    fun `refusing in the middle tells how many are already gone and keeps the rest selected`() {
        selectMany(4_100)
        button("휴지통으로 보내기").performClick()
        answer(Activity.RESULT_OK)
        answer(Activity.RESULT_CANCELED)

        waitForText("2,000장은 휴지통으로 보냈고 2,100장은 보내지 않았어요")
        viewModel.state.value.ids shouldBe (1L..2_100L).toSet()
    }

    @Test
    fun `what was being asked is remembered after the app was ended, so the answer goes on with the rest`() {
        selectMany(2_001)
        button("휴지통으로 보내기").performClick()
        waitToBeAsked()

        system.reply = null
        restart()
        compose.runOnUiThread { viewModel.onAnswer(allowed = true) }
        answer(Activity.RESULT_CANCELED)

        asked.map { it.second.size } shouldBe listOf(2_000, 1)
        waitForText("2,000장은 휴지통으로 보냈고 1장은 보내지 않았어요")
    }

    @Test
    fun `an app ended before the system could ask asks again`() {
        show()
        longPress(28)
        system.hold = CompletableDeferred()
        button("휴지통으로 보내기").performClick()
        compose.waitForIdle()
        system.hold = null
        restart()
        answer(Activity.RESULT_OK)
        compose.onNodeWithText("6월").assertExists()
    }

    @Test
    fun `ending between two requests asks no more and tells what is already gone`() {
        selectMany(2_100)
        button("휴지통으로 보내기").performClick()
        waitToBeAsked()
        val held = CompletableDeferred<Unit>()
        system.hold = held
        answer(Activity.RESULT_OK)
        button("고르기 끝내기").performClick()
        held.complete(Unit)

        waitForText("2,000장은 휴지통으로 보냈고 100장은 보내지 않았어요")
        system.reply shouldBe null
        viewModel.state.value.ids shouldBe emptySet()
    }

    @Test
    fun `a finger that trembles on the last row does not scroll the grid`() {
        grid = photosByDay(YearMonth.of(2026, 6) to 90, perDay = 90)
        items = GridItems(grid)
        show()
        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            down(Offset(200f, bottom - 20f))
            advanceEventTime(1_000L)
            moveBy(Offset(0f, 2f))
        }
        compose.mainClock.advanceTimeBy(1_000L)
        compose.onNode(hasScrollToIndexAction()).performTouchInput { up() }
        compose.onNodeWithText("1장 고름").assertExists()
    }

    @Test
    fun `nothing can be added while the system is asking`() {
        show()
        longPress(28)
        button("휴지통으로 보내기").performClick()
        button("휴지통으로 보내기").performClick()
        photoOf(27).performClick()
        answer(Activity.RESULT_CANCELED)

        asked shouldBe listOf("trash" to listOf(28L))
        compose.onNodeWithText("1장 고름").assertExists()
    }
}
