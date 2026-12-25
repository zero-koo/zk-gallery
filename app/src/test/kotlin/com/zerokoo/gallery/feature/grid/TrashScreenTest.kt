package com.zerokoo.gallery.feature.grid

import android.app.Activity
import android.view.MotionEvent
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.TrashRepository
import com.zerokoo.gallery.data.repository.TrashRepositoryImpl
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakeSystemDialog
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/** 2026년 6월 1일부터 하루 한 장씩 있고, 번호가 날짜다. 1~5일은 휴지통에 있다. 지금은 6월 28일 12시다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class TrashScreenTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val now = Instant.parse("2026-06-28T12:00:00Z")
    private val expires = (1L..5L).associateWith { now.plusSeconds(it * 5 * 86_400).toEpochMilli() }.toMutableMap()
    private val source = FakeMediaStorePhotoSource()

    private fun fill(trashed: Int = 5) =
        source.setPhotos(
            (1L..trashed + 1L).map {
                photo(it, now.minusSeconds((28 - it) * 86_400).toEpochMilli(), isTrashed = it <= trashed, expiresUtc = expires[it])
            },
        )

    private val system = FakeSystemDialog { compose }
    private val hidden by lazy { HiddenPhotos(source) }
    private val time = FixedTimeProvider(Clock.fixed(now, ZoneOffset.UTC))
    private val trash =
        object : TrashRepository by TrashRepositoryImpl(source, time, flowOf(ZoneOffset.UTC), mutations = null) {
            override suspend fun buildRestoreRequest(ids: List<Long>) = system.request("restore", ids)

            override suspend fun buildDeletePermanentlyRequest(ids: List<Long>) = system.request("delete", ids)
        }

    private var saved = SavedStateHandle()
    private var savedSelection = SavedStateHandle()
    private lateinit var viewModel: TrashViewModel
    private lateinit var selecting: SelectionViewModel
    private var process by mutableIntStateOf(0)

    private fun createViewModels() {
        val favorites = FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider)
        val photos = PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
        viewModel = TrashViewModel(saved, trash, FakeGridSettings(), time)
        selecting = SelectionViewModel(savedSelection, photos, favorites, trash, hidden)
    }

    private fun show() {
        if (!::viewModel.isInitialized) createViewModels()
        compose.runOnUiThread {
            compose.activity.setContent {
                key(process) {
                    CompositionLocalProvider(LocalActivityResultRegistryOwner provides system) {
                        GalleryTheme { TrashScreen(onBack = {}, viewModel, selecting) }
                    }
                }
            }
        }
    }

    @Suppress("RestrictedApi") // 공개된 길로 상태를 담고 되살리려면 가짜 SavedStateRegistryOwner 를 만들어야 한다.
    private fun restart() {
        saved = SavedStateHandle.createHandle(saved.savedStateProvider().saveState(), null)
        savedSelection = SavedStateHandle.createHandle(savedSelection.savedStateProvider().saveState(), null)
        createViewModels()
        process++
        compose.waitForIdle()
    }

    @Test
    fun `folding while the trash tells what was not restored keeps it`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(4).performClick()
        press("되돌리기")
        system.answer(Activity.RESULT_CANCELED)
        waitForText("되돌리지 않았어요")
        compose.activityRule.scenario.recreate()
        show()

        waitForText("되돌리지 않았어요")
        compose.onNodeWithText("1장 고름").assertExists()
    }

    private fun shown(): List<String> =
        compose
            .onAllNodes(hasContentDescription("일 사진", substring = true))
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.ContentDescription].single() }

    private fun waitForDays(vararg days: Int) =
        compose.waitUntil(5_000L) {
            shown().map { Regex("(\\d+)일").find(it)!!.groupValues[1].toInt() } == days.toList()
        }

    private fun photoOf(day: Int): SemanticsNodeInteraction = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진", substring = true)

    private fun press(name: String) =
        compose
            .onNode((hasText(name) or hasContentDescription(name)) and hasClickAction() and !hasAnyAncestor(isDialog()))
            .performClick()

    private fun confirm() = compose.onNode(hasText("완전히 지우기") and hasAnyAncestor(isDialog())).performClick()

    private fun waitForText(text: String) = compose.waitUntil(5_000L) { compose.onNodeWithText(text).isDisplayed() }

    /** 시스템이 허락받은 대로 했다. */
    private fun allow(done: (Long) -> Unit) {
        system.waitToBeAsked()
        system.asked
            .last()
            .second
            .forEach(done)
        source.markChanged()
        system.answer(Activity.RESULT_OK)
    }

    private fun restore(id: Long) = source.mutate(id) { it.copy(isTrashed = false) }

    @Test
    fun `only trashed photos are shown, each with the day it will be deleted`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        shown().first() shouldBe "2026년 6월 5일 사진, 2026년 7월 23일에 완전히 지워짐"
    }

    @Test
    fun `an empty trash says so and has nothing to empty`() {
        fill(trashed = 0)
        show()
        waitForText("지운 사진이 없어요")
        compose.onNodeWithText("비우기").assertDoesNotExist()
    }

    @Test
    fun `photos that will be deleted within a day are told once, also after the app was ended`() {
        expires[1L] = now.plusSeconds(86_400).toEpochMilli()
        expires[2L] = now.plusSeconds(3_600).toEpochMilli()
        fill()
        show()
        waitForText("2장이 24시간 안에 완전히 지워져요")

        restart()
        waitForDays(5, 4, 3, 2, 1)
        compose.onNodeWithText("2장이 24시간 안에 완전히 지워져요").assertDoesNotExist()
    }

    @Test
    fun `a tap selects, and restoring takes the photo out at once and lets the grids show it`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        hidden.onTrashed(listOf(4L))
        photoOf(4).performClick()
        compose.onNodeWithText("1장 고름").assertExists()
        press("되돌리기")
        allow(::restore)

        waitForDays(5, 3, 2, 1)
        compose.onNodeWithText("휴지통").assertExists()
        hidden.state.value.inGrids shouldBe emptySet()
    }

    @Test
    fun `deleting asks first with the number of photos and cannot be undone`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(4).performClick()
        photoOf(2).performClick()
        press("완전히 지우기")
        compose.onNodeWithText("사진 2장을 완전히 지울까요?").assertExists()
        compose.onNodeWithText("고른 사진 2장이 이 기기에서 지워져요. 되돌릴 수 없어요.").assertExists()

        compose.onNodeWithText("취소").performClick()
        system.asked shouldBe emptyList()
        compose.onNodeWithText("2장 고름").assertExists()

        press("완전히 지우기")
        confirm()
        allow(source::delete)
        system.asked shouldBe listOf("delete" to listOf(4L, 2L))
        waitForDays(5, 3, 1)
    }

    /** 대화 상자의 창에 실제로 손가락을 댄다. [flags] 는 다른 앱이 덮었을 때 시스템이 붙이는 것이다. */
    private fun touchDelete(flags: Int) {
        val center =
            compose
                .onNodeWithText("완전히 지우기")
                .fetchSemanticsNode()
                .boundsInRoot.center
        val window = ShadowDialog.getLatestDialog().window!!.decorView
        compose.runOnUiThread {
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val pointer =
                    MotionEvent.PointerProperties().apply {
                        id = 0
                        toolType = MotionEvent.TOOL_TYPE_FINGER
                    }
                val at =
                    MotionEvent.PointerCoords().apply {
                        x = center.x
                        y = center.y
                        pressure = 1f
                        size = 1f
                    }
                val event =
                    MotionEvent.obtain(
                        0L,
                        if (action == MotionEvent.ACTION_DOWN) 0L else 50L,
                        action,
                        1,
                        arrayOf(pointer),
                        arrayOf(at),
                        0,
                        0,
                        1f,
                        1f,
                        0,
                        0,
                        android.view.InputDevice.SOURCE_TOUCHSCREEN,
                        flags,
                    )
                window.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        compose.waitForIdle()
    }

    @Test
    fun `the button that deletes does not hear touches while another app covers it`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        compose.onNodeWithText("비우기").performClick()
        touchDelete(MotionEvent.FLAG_WINDOW_IS_OBSCURED)
        compose.onNode(isDialog()).assertExists()
        system.asked shouldBe emptyList()

        touchDelete(flags = 0)
        compose.onNode(isDialog()).assertDoesNotExist()
        system.waitToBeAsked()
    }

    @Test
    fun `emptying asks again after each answer until nothing is left, without looking selected`() {
        fill(trashed = 4_001)
        show()
        compose.waitUntil(5_000L) { shown().isNotEmpty() }
        compose.onNodeWithText("비우기").performClick()
        compose.onNodeWithText("휴지통의 사진 4,001장이 모두 이 기기에서 지워져요. 되돌릴 수 없어요.").assertExists()
        confirm()
        system.waitToBeAsked()
        compose.onNode(hasText("고름", substring = true)).assertDoesNotExist()
        repeat(3) { allow(source::delete) }

        waitForText("지운 사진이 없어요")
        system.asked.map { it.second.size } shouldBe listOf(2_000, 2_000, 1)
        system.asked.flatMap { it.second }.toSet() shouldBe (1L..4_001L).toSet()
    }

    @Test
    fun `refusing in the middle stops emptying and leaves nothing selected`() {
        fill(trashed = 2_100)
        show()
        compose.waitUntil(5_000L) { shown().isNotEmpty() }
        compose.onNodeWithText("비우기").performClick()
        confirm()
        allow(source::delete)
        system.answer(Activity.RESULT_CANCELED)

        waitForText("2,000장은 완전히 지웠고 100장은 지우지 않았어요")
        system.reply shouldBe null
        compose.onNode(hasText("고름", substring = true)).assertDoesNotExist()
    }

    @Test
    fun `when the device deletes nothing though allowed, it is told and not asked again`() {
        fill(trashed = 2_100)
        show()
        compose.waitUntil(5_000L) { shown().isNotEmpty() }
        compose.onNodeWithText("비우기").performClick()
        confirm()
        allow { }

        waitForText("지우지 않았어요")
        system.asked.size shouldBe 1
    }

    @Test
    fun `a photo deleted before the button was pressed is not asked for, and told after the answer`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(5).performClick()
        photoOf(4).performClick()
        source.delete(5L)
        press("되돌리기")
        allow(::restore)
        system.asked shouldBe listOf("restore" to listOf(4L))
        waitForText("1장은 이미 지워졌거나 휴지통에서 빠졌어요")
    }

    @Test
    fun `a photo deleted while the system was asking is told`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(5).performClick()
        photoOf(4).performClick()
        press("되돌리기")
        allow { if (it == 5L) source.delete(it) else restore(it) }
        waitForText("1장은 이미 지워졌거나 휴지통에서 빠졌어요")
        waitForDays(3, 2, 1)
    }

    @Test
    fun `when none are left the system is not asked`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(5).performClick()
        source.delete(5L)
        press("되돌리기")
        waitForText("1장은 이미 지워졌거나 휴지통에서 빠졌어요")
        system.asked shouldBe emptyList()
        compose.onNodeWithText("휴지통").assertExists()
    }

    @Test
    fun `when the trash cannot be read nothing is asked and nothing changes`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(5).performClick()
        source.failsToAnswer = true
        press("되돌리기")
        waitForText("되돌리지 않았어요")
        system.asked shouldBe emptyList()
        compose.onNodeWithText("1장 고름").assertExists()
    }

    /** 두 장을 지우라고 허락했는데, 되었는지 아직 읽지 못한다. */
    private fun deleteTwoWithoutKnowing(works: Boolean) {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        photoOf(5).performClick()
        photoOf(4).performClick()
        press("완전히 지우기")
        confirm()
        system.waitToBeAsked()
        source.failsToAnswer = true
        if (works) listOf(5L, 4L).forEach(source::delete)
        system.answer(Activity.RESULT_OK)
    }

    private fun readable() {
        source.failsToAnswer = false
        source.markChanged()
    }

    @Test
    fun `closing while the result is checked cannot turn the next change into a deletion`() {
        deleteTwoWithoutKnowing(works = true)
        press("고르기 끝내기")
        compose.onNodeWithText("휴지통").assertExists()
        photoOf(3).performClick()
        readable()
        waitForDays(3, 2, 1)

        // 확인이 끝날 때까지는 고르지 못한다.
        compose.waitUntil(5_000L) {
            photoOf(3).performClick()
            compose.onNodeWithText("1장 고름").isDisplayed()
        }
        photoOf(2).performClick()
        press("되돌리기")
        allow(::restore)
        system.asked shouldBe listOf("delete" to listOf(5L, 4L), "restore" to listOf(3L, 2L))
        waitForDays(1)
    }

    @Test
    fun `photos are not hidden as deleted until it is known that they are`() {
        deleteTwoWithoutKnowing(works = false)
        photoOf(5).assertExists()
        readable()
        waitForText("지우지 않았어요")
        waitForDays(5, 4, 3, 2, 1)
        compose.onNodeWithText("2장 고름").assertExists()
    }

    @Test
    fun `closing between two requests counts what was just deleted`() {
        fill(trashed = 2_100)
        show()
        compose.waitUntil(5_000L) { shown().isNotEmpty() }
        compose.runOnUiThread { selecting.ask(SystemChange.DeletePermanently, (1L..2_100L).toSet()) }
        system.waitToBeAsked()
        system.asked
            .last()
            .second
            .forEach(source::delete)
        source.failsToAnswer = true
        system.answer(Activity.RESULT_OK)
        press("고르기 끝내기")
        readable()
        waitForText("2,000장은 완전히 지웠고 100장은 지우지 않았어요")
        system.asked.size shouldBe 1
    }

    @Test
    fun `an app ended while the result was checked counts the deleted photos as deleted, not as missing`() {
        deleteTwoWithoutKnowing(works = true)
        restart()
        readable()
        waitForDays(3, 2, 1)
        compose.onNodeWithText("휴지통").assertExists()
        compose.onNode(hasText("휴지통에서 빠졌어요", substring = true)).assertDoesNotExist()
        system.asked.size shouldBe 1
    }

    @Test
    fun `emptying goes on after the app was ended before the system could ask`() {
        fill()
        show()
        waitForDays(5, 4, 3, 2, 1)
        system.hold = CompletableDeferred()
        compose.onNodeWithText("비우기").performClick()
        confirm()
        compose.waitForIdle()
        system.hold = null
        restart()
        allow(source::delete)
        waitForText("지운 사진이 없어요")
    }
}
