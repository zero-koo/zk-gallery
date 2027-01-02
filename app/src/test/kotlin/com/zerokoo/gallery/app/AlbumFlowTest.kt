package com.zerokoo.gallery.app

import android.os.Looper
import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.size
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.TagRepositoryImpl
import com.zerokoo.gallery.feature.albums.AddToAlbumSheet
import com.zerokoo.gallery.feature.albums.AddToAlbumViewModel
import com.zerokoo.gallery.feature.albums.AlbumsScreen
import com.zerokoo.gallery.feature.albums.AlbumsViewModel
import com.zerokoo.gallery.feature.albums.TagsViewModel
import com.zerokoo.gallery.feature.grid.AlbumScreen
import com.zerokoo.gallery.feature.grid.AlbumViewModel
import com.zerokoo.gallery.feature.grid.CoverScreen
import com.zerokoo.gallery.feature.grid.CoverViewModel
import com.zerokoo.gallery.feature.grid.SelectionViewModel
import com.zerokoo.gallery.feature.viewer.ViewerScreen
import com.zerokoo.gallery.feature.viewer.ViewerViewModel
import com.zerokoo.gallery.support.DrawnDecoder
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakePlaces
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoSheets
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** 앨범의 화면들을 앱의 경로로 잇는다. 1일부터 5일까지 하루 한 장씩 있고 번호가 날짜다. 1~3 은 카메라, 4~5 는 받은 사진이다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class AlbumFlowTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val source =
        FakeMediaStorePhotoSource().apply {
            setPhotos(
                (1L..5L).map { day ->
                    photo(
                        day,
                        dateTakenUtc = Instant.parse("2026-06-0${day}T12:00:00Z").toEpochMilli(),
                        bucketId = if (day <= 3) 1L else 2L,
                        bucketDisplayName = if (day <= 3) "Camera" else "Download",
                    )
                },
            )
        }
    private val zones = flowOf(ZoneOffset.UTC)

    /** 있으면 끝날 때까지 앨범이 저장되지 않는다. */
    private var saving: CompletableDeferred<Unit>? = null
    private val albums by lazy {
        val real = AlbumRepositoryImpl(source, room.db.albumDao(), DefaultTimeProvider, zones)
        object : AlbumRepository by real {
            override suspend fun createAlbum(name: String): Long {
                saving?.await()
                return real.createAlbum(name)
            }
        }
    }

    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private val photos by lazy { PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, zones) }
    private val calendar by lazy {
        CalendarRepositoryImpl(room.db.photoIndexDao(), DefaultTimeProvider, zones, flowOf(Unit), flowOf(emptySet()))
    }
    private val decoder = DrawnDecoder()
    private val settings = FakeGridSettings()
    private val hidden by lazy { HiddenPhotos(source) }
    private val tags by lazy { TagRepositoryImpl(source, room.db.tagDao()) }
    private val sheets =
        PhotoSheets(
            pickAlbum = { ids, onClose ->
                AddToAlbumSheet(ids, onClose) { viewModel(key = it) { AddToAlbumViewModel(createSavedStateHandle(), albums) } }
            },
            editTags = NoSheets.editTags,
        )

    private fun openAlbums(until: String = "Camera") {
        show()
        compose.onNode(hasText("앨범") and isSelectable()).performClick()
        waitForText(until)
    }

    private fun show() =
        compose.runOnUiThread {
            compose.activity.setContent {
                GalleryTheme {
                    GalleryApp(
                        photos = { _, _ -> PlaceholderScreen(R.string.photos) },
                        calendar = {},
                        day = { _, _, _ -> },
                        map = { _, _ -> },
                        place = { _, _, _ -> },
                        favorites = { _, _, _ -> },
                        albums = { onOpenAlbum, onOpenTag ->
                            AlbumsScreen(onOpenAlbum, onOpenTag, viewModel { AlbumsViewModel(albums) }, viewModel { TagsViewModel(tags) })
                        },
                        tag = { _, _, _ -> },
                        album = { viewedId, onOpen, links ->
                            AlbumScreen(
                                viewedId,
                                onOpen,
                                links,
                                sheets,
                                viewModel = viewModel { AlbumViewModel(createSavedStateHandle(), albums, favorites, settings) },
                                selectionViewModel =
                                    viewModel {
                                        SelectionViewModel(createSavedStateHandle(), photos, favorites, NoTrash, hidden)
                                    },
                            )
                        },
                        cover = { onBack -> CoverScreen(onBack, viewModel { CoverViewModel(createSavedStateHandle(), albums, settings) }) },
                        trash = {},
                        settings = { _, _, _ -> },
                        viewer = { onShow, onBack ->
                            ViewerScreen(
                                onShow,
                                onBack,
                                sheets,
                                viewModel {
                                    ViewerViewModel(
                                        saved = createSavedStateHandle(),
                                        photos,
                                        favorites,
                                        calendar,
                                        albums,
                                        places = FakePlaces(),
                                        tags,
                                        hidden,
                                        decoder,
                                    )
                                },
                            )
                        },
                    )
                }
            }
        }

    private fun trip(vararg ids: Long): Long = runBlocking { albums.createAlbum("여행").also { albums.addToAlbum(it, ids.toList()) } }

    private fun tripNow() = runBlocking { albums.albumsFlow().first() }.first()

    private fun waitForText(text: String) =
        compose.waitUntil(5_000L) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    /** 돌아온 목록은 떠날 때의 것을 먼저 그리고 새로 읽는다. */
    private fun waitForNoText(text: String) = compose.waitUntil(5_000L) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty() }

    /** 전체 화면에는 옆 사진도 화면 밖에 놓여 있어, 보이는 것을 기다린다. */
    private fun waitForPhoto(day: Int) = compose.waitUntil(5_000L) { photoOf(day).isDisplayed() }

    private fun photoOf(day: Int) = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진")

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private val nameField get() = compose.onNode(hasSetTextAction())

    private fun manage(item: String) {
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("앨범 관리").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("앨범 관리").performClick()
        compose.onNodeWithText(item).performClick()
    }

    @Test
    fun `an album reads its name and count, and the kinds can be seen apart`() {
        trip(1L, 4L)
        openAlbums()
        compose.onNode(hasText("여행") and hasContentDescription("2장")).assertIsDisplayed()
        compose.onNode(hasText("Camera") and hasContentDescription("3장")).assertIsDisplayed()
        compose.onNode(hasText("Download") and hasContentDescription("2장")).assertIsDisplayed()

        compose.onNode(hasText("기기 앨범") and isSelectable()).performClick()
        compose.onNodeWithText("여행").assertDoesNotExist()
        compose.onNodeWithText("Camera").assertIsDisplayed()

        compose.onNode(hasText("내 앨범") and isSelectable()).performClick()
        compose.onNodeWithText("여행").assertIsDisplayed()
        compose.onNodeWithText("Camera").assertDoesNotExist()
    }

    @Test
    fun `a new album needs a name, opens empty and leads to the photos`() {
        openAlbums()
        press("새 앨범")
        inDialog("만들기").assertIsNotEnabled()
        nameField.performTextInput("   ")
        inDialog("만들기").assertIsNotEnabled()
        nameField.performTextReplacement(" 제주\n여행 ")
        inDialog("만들기").performClick()

        waitForText("앨범이 비어 있어요")
        compose.onNodeWithText("제주 여행").assertIsDisplayed()
        compose.onNodeWithText("사진 보러 가기").performClick()
        compose.onNode(hasText("사진") and isSelectable()).assertIsSelected()
    }

    @Test
    fun `photos opened from an album move only within that album`() {
        trip(1L, 3L, 5L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        waitForPhoto(5)
        photoOf(4).assertDoesNotExist()
        photoOf(3).performClick()
        compose.waitUntil(5_000L) { decoder.read.map { it.first }.toSet() == setOf(1L, 3L, 5L) }

        repeat(3) {
            compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        photoOf(1).assertIsDisplayed()
        repeat(3) {
            compose.onRoot().performTouchInput { swipeRight() }
            compose.waitForIdle()
        }
        photoOf(5).assertIsDisplayed()
        decoder.read.map { it.first }.toSet() shouldBe setOf(1L, 3L, 5L)
    }

    @Test
    fun `photos opened from a device album move only within that folder, which can not be managed`() {
        openAlbums()
        compose.onNodeWithText("Download").performClick()
        waitForPhoto(4)
        compose.onNodeWithContentDescription("앨범 관리").assertDoesNotExist()
        photoOf(4).performClick()
        compose.waitUntil(5_000L) { decoder.read.map { it.first }.toSet() == setOf(4L, 5L) }
        repeat(2) {
            compose.onRoot().performTouchInput { swipeLeft() }
            compose.waitForIdle()
        }
        photoOf(4).assertIsDisplayed()
        decoder.read.map { it.first }.toSet() shouldBe setOf(4L, 5L)
    }

    @Test
    fun `photos can be selected in an album`() {
        trip(1L, 4L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        waitForPhoto(4)
        photoOf(4).performTouchInput { longClick() }
        compose.onNodeWithText("1장 고름").assertIsDisplayed()
        compose.onNodeWithContentDescription("앨범 관리").assertDoesNotExist()
        compose.onNodeWithText("즐겨찾기").performClick()
        compose.waitUntil(5_000L) { runBlocking { favorites.favoriteIdsFlow().first() } == setOf(4L) }
    }

    @Test
    fun `an album made after another was opened does not take its place`() {
        trip(1L, 2L)
        openAlbums()
        press("새 앨범")
        nameField.performTextReplacement("제주")
        saving = CompletableDeferred()
        inDialog("만들기").performClick()
        compose.onNodeWithText("여행").performClick()
        waitForPhoto(1)
        saving!!.complete(Unit)
        compose.waitUntil(5_000L) { runBlocking { albums.albumsFlow().first() }.any { it.name == "제주" } }
        compose.waitForIdle()
        photoOf(2).performClick()
        waitForPhoto(2)
        // 누른 사진이 먼저 오고, 목록이 온 뒤에야 넘어간다.
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            decoder.read.any { it.first == 1L }
        }
        compose.onRoot().performTouchInput { swipeLeft() }
        waitForPhoto(1)
    }

    @Test
    fun `the device albums say so when there are none`() {
        (1L..5L).forEach(source::delete)
        openAlbums(until = "전체")
        compose.onNode(hasText("기기 앨범") and isSelectable()).performClick()
        compose.onNodeWithText("아직 사진이 없어요").assertIsDisplayed()
    }

    private fun select(vararg days: Int) {
        waitForPhoto(days.first())
        photoOf(days.first()).performTouchInput { longClick() }
        days.drop(1).forEach { photoOf(it).performClick() }
    }

    private fun press(button: String) = compose.onNodeWithContentDescription(button).performClick()

    private fun inTrip() =
        runBlocking {
            room.db
                .albumDao()
                .allMembersFlow()
                .first()
        }.map { it.mediaStoreId }.toSet()

    @Test
    fun `selected photos go into a new album`() {
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1, 3)
        press("앨범에 넣기")
        waitForText("새 앨범")
        compose.onNodeWithText("새 앨범").performClick()
        nameField.performTextReplacement("제주")
        inDialog("만들어 넣기").performClick()

        waitForText("‘제주’에 2장 넣었어요")
        tripNow().run { name to count } shouldBe ("제주" to 2)
        inTrip() shouldBe setOf(1L, 3L)
        compose.onNodeWithText("2장 고름").assertIsDisplayed()
    }

    @Test
    fun `folding while the sheet closes tells what was added, and the sheet stays closed`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1, 2)
        press("앨범에 넣기")
        waitForText("여행")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(5_000L) {
            compose.mainClock.advanceTimeByFrame()
            inTrip() == setOf(1L, 2L)
        }
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("새 앨범").assertExists()
        compose.activityRule.scenario.recreate()
        show()
        compose.mainClock.autoAdvance = true

        waitForText("‘여행’에 2장 넣었어요")
        compose.onNodeWithText("새 앨범").assertDoesNotExist()
        compose.onNodeWithText("2장 고름").assertIsDisplayed()
    }

    @Test
    fun `folding while a snackbar is shown keeps it, and it still goes away by itself`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1, 2)
        addToTrip()
        compose.activityRule.scenario.recreate()
        show()

        waitForText("‘여행’에 2장 넣었어요")
        compose.mainClock.advanceTimeBy(5_000L)
        waitForNoText("‘여행’에 2장 넣었어요")
    }

    @Test
    fun `folding while the viewer shows a snackbar keeps it`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        waitForPhoto(2)
        photoOf(2).performClick()
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("앨범에 넣기").fetchSemanticsNodes().isNotEmpty() }
        addToTrip()
        compose.activityRule.scenario.recreate()
        show()

        waitForText("‘여행’에 1장 넣었어요")
    }

    @Test
    fun `a snackbar does not come back after another screen was open`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1)
        addToTrip()
        press("고르기 끝내기")
        compose.mainClock.autoAdvance = false
        photoOf(2).performClick()
        repeat(60) { compose.mainClock.advanceTimeByFrame() }
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        repeat(60) { compose.mainClock.advanceTimeByFrame() }

        photoOf(2).assertExists()
        compose.onNodeWithText("‘여행’에 1장 넣었어요").assertDoesNotExist()
    }

    @Test
    fun `folding on the way to another screen does not bring an old snackbar back later`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1)
        addToTrip()
        press("고르기 끝내기")
        compose.mainClock.autoAdvance = false
        photoOf(2).performClick()
        repeat(5) { compose.mainClock.advanceTimeByFrame() }
        compose.onNodeWithText("‘여행’에 1장 넣었어요").assertExists()
        compose.activityRule.scenario.recreate()
        show()
        compose.mainClock.autoAdvance = true
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("앨범에 넣기").fetchSemanticsNodes().isNotEmpty() }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMinutes(1))
        compose.mainClock.autoAdvance = false
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        repeat(60) { compose.mainClock.advanceTimeByFrame() }

        photoOf(2).assertExists()
        compose.onNodeWithText("‘여행’에 1장 넣었어요").assertDoesNotExist()
    }

    private fun addToTrip() {
        press("앨범에 넣기")
        waitForText("여행")
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(5_000L) { compose.onAllNodesWithText("넣었어요", substring = true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `a sheet that vanished with its photos leaves nothing for the next one`() {
        trip()
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1)
        press("앨범에 넣기")
        waitForText("여행")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(5_000L) {
            compose.mainClock.advanceTimeByFrame()
            inTrip() == setOf(1L)
        }
        source.delete(1L)
        source.markChanged()
        compose.waitUntil(5_000L) {
            compose.mainClock.advanceTimeByFrame()
            compose.onAllNodesWithText("새 앨범").fetchSemanticsNodes().isEmpty()
        }
        compose.mainClock.autoAdvance = true
        compose.onNodeWithText("‘여행’에 1장 넣었어요").assertDoesNotExist()

        select(2)
        press("앨범에 넣기")
        waitForText("새 앨범")
    }

    @Test
    @Config(qualifiers = "+w411dp-h380dp")
    fun `a low window names an album with buttons that have names`() {
        openAlbums(until = "전체")
        compose.onNodeWithContentDescription("새 앨범").performSemanticsAction(SemanticsActions.OnClick)
        inDialogNamed("만들기").assertIsNotEnabled()
        inDialogNamed("취소").assertIsEnabled()
        nameField.performTextInput("제주")
        inDialogNamed("만들기").performClick()
        waitForText("앨범이 비어 있어요")
        tripNow().name shouldBe "제주"
    }

    private fun inDialogNamed(name: String) =
        compose.onNode(hasContentDescription(name) and hasClickAction() and hasAnyAncestor(isDialog()))

    @Test
    @Config(qualifiers = "+w228dp-h500dp")
    fun `a very narrow window shows how many are selected and keeps every action`() {
        trip(1L, 4L)
        openAlbums(until = "여행")
        // 이 창에서는 앨범이 메뉴 뒤에 있어 손가락으로 누르면 메뉴가 눌린다.
        compose.onNodeWithText("여행").performSemanticsAction(SemanticsActions.OnClick)
        select(4)
        compose.onNodeWithText("1장", substring = true).assertIsDisplayed()
        listOf("고르기 끝내기", "더 보기", "공유", "즐겨찾기", "앨범에 넣기", "태그", "휴지통으로 보내기").forEach { name ->
            val button = compose.onNode((hasText(name) or hasContentDescription(name)) and hasClickAction())
            val size = button.assertIsDisplayed().getUnclippedBoundsInRoot().size
            // 점으로 맞추며 0.5dp 까지 모자랄 수 있다.
            minOf(size.width, size.height) shouldBeGreaterThan 47.5.dp
        }
        press("더 보기")
        compose.onNodeWithText("앨범에서 빼기").assertIsDisplayed()
    }

    @Test
    fun `adding to an album counts only the photos that were not there`() {
        trip(1L)
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        select(1, 2)
        press("앨범에 넣기")
        waitForText("여행")
        compose.onNodeWithText("여행").performClick()
        waitForText("‘여행’에 1장 넣었어요")
        inTrip() shouldBe setOf(1L, 2L)

        press("앨범에 넣기")
        waitForText("여행")
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(10_000L) { compose.onAllNodesWithText("이미 ‘여행’에 있어요").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `taking photos out of an album says they stay, and they do`() {
        trip(1L, 2L, 4L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        select(1, 4)
        press("더 보기")
        compose.onNodeWithText("앨범에서 빼기").performClick()
        compose.onNodeWithText("2장을 앨범에서 뺄까요?").assertIsDisplayed()
        compose.onNodeWithText("앨범에서만 빠져요. 사진은 지워지지 않고 기기에 남아요.").assertIsDisplayed()
        inDialog("빼기").performClick()

        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("2026년 6월 4일 사진").fetchSemanticsNodes().isEmpty() }
        photoOf(2).assertIsDisplayed()
        compose.onNodeWithText("여행").assertIsDisplayed()
        inTrip() shouldBe setOf(2L)
        runBlocking { source.queryRowsForSync() }!!.map { it.mediaStoreId }.toSet() shouldBe (1L..5L).toSet()
    }

    @Test
    fun `a question about photos that are gone does not come back for the next selection`() {
        trip(1L, 2L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        select(1)
        press("더 보기")
        compose.onNodeWithText("앨범에서 빼기").performClick()
        source.delete(1L)
        source.markChanged()
        waitForNoText("1장을 앨범에서 뺄까요?")

        select(2)
        compose.onNodeWithText("1장 고름").assertIsDisplayed()
        compose.onNodeWithText("1장을 앨범에서 뺄까요?").assertDoesNotExist()
    }

    @Test
    fun `the viewer adds the photo to an album`() {
        trip(1L)
        openAlbums()
        compose.onNodeWithText("Camera").performClick()
        waitForPhoto(2)
        photoOf(2).performClick()
        compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("앨범에 넣기").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("더 보기").assertDoesNotExist()
        press("앨범에 넣기")
        waitForText("여행")
        compose.onNodeWithText("여행").performClick()
        waitForText("‘여행’에 1장 넣었어요")
        inTrip() shouldBe setOf(1L, 2L)
    }

    @Test
    fun `taking the seen photo out goes to the next one, and the last one closes the viewer`() {
        trip(1L, 3L, 5L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        waitForPhoto(3)
        photoOf(3).performClick()

        fun takeOut() {
            compose.waitUntil(5_000L) { compose.onAllNodesWithContentDescription("더 보기").fetchSemanticsNodes().isNotEmpty() }
            press("더 보기")
            compose.onNodeWithText("앨범에서 빼기").performClick()
            inDialog("빼기").performClick()
        }
        compose.waitUntil(5_000L) { decoder.read.map { it.first }.toSet() == setOf(1L, 3L, 5L) }
        takeOut()
        waitForPhoto(1)
        photoOf(1).assertIsDisplayed()
        photoOf(3).assertDoesNotExist()

        takeOut()
        waitForPhoto(5)
        photoOf(5).assertIsDisplayed()
        takeOut()
        waitForText("앨범이 비어 있어요")
        compose.waitUntil(5_000L) { inTrip().isEmpty() }
    }

    @Test
    fun `renaming starts from the name and changes the title`() {
        trip(1L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        manage("이름 바꾸기")
        nameField.assert(hasText("여행"))
        nameField.performTextReplacement("제주")
        inDialog("저장").performClick()
        waitForText("제주")
        tripNow().name shouldBe "제주"

        compose.onNodeWithContentDescription("뒤로").performClick()
        waitForText("Camera")
        waitForText("제주")
    }

    @Test
    fun `the photo tapped while choosing a cover becomes the cover, and it can go back to automatic`() {
        trip(1L, 3L, 5L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        manage("표지 고르기")
        waitForText("표지 고르기")
        waitForPhoto(1)
        // 여러 장을 고르지 않는 격자라 길게 눌러도 누른 것이다.
        photoOf(1).performTouchInput { longClick() }
        waitForText("여행")
        tripNow().cover?.mediaStoreId shouldBe 1L

        manage("표지 고르기")
        waitForText("자동으로 되돌리기")
        compose.onNodeWithText("자동으로 되돌리기").performClick()
        waitForText("여행")
        tripNow().cover?.mediaStoreId shouldBe 5L
    }

    @Test
    fun `deleting an album says the photos stay, and returns to the albums`() {
        trip(1L, 2L)
        openAlbums()
        compose.onNodeWithText("여행").performClick()
        manage("앨범 지우기")
        compose.onNodeWithText("앨범만 지워요. 사진은 지워지지 않고 기기에 남아요.").assertIsDisplayed()
        inDialog("취소").performClick()
        waitForPhoto(1)

        manage("앨범 지우기")
        inDialog("앨범 지우기").performClick()
        waitForText("Camera")
        waitForNoText("여행")
        compose.onNode(hasText("Camera") and hasContentDescription("3장")).assertIsDisplayed()
    }

    @Test
    fun `when the last photo of a device album is gone it says so and goes back`() {
        openAlbums()
        compose.onNodeWithText("Download").performClick()
        waitForPhoto(4)
        source.delete(4L)
        source.delete(5L)
        source.markChanged()
        waitForText("이제 사진이 없어요")
        compose.onNodeWithText("Download").assertIsDisplayed()
        compose.onNodeWithText("뒤로").performClick()
        waitForText("Camera")
        waitForNoText("Download")
    }
}
