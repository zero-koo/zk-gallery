package com.zerokoo.gallery.app

import androidx.activity.compose.setContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.TagRepositoryImpl
import com.zerokoo.gallery.feature.albums.AlbumsScreen
import com.zerokoo.gallery.feature.albums.AlbumsViewModel
import com.zerokoo.gallery.feature.albums.EditTagsSheet
import com.zerokoo.gallery.feature.albums.EditTagsViewModel
import com.zerokoo.gallery.feature.albums.TagsViewModel
import com.zerokoo.gallery.feature.grid.SelectionViewModel
import com.zerokoo.gallery.feature.grid.TagScreen
import com.zerokoo.gallery.feature.grid.TagViewModel
import com.zerokoo.gallery.feature.viewer.OpenedFrom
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
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.ZoneOffset

/** 태그의 화면들을 앱의 경로로 잇는다. 1일부터 5일까지 하루 한 장씩 있고 번호가 날짜다. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class TagFlowTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val source =
        FakeMediaStorePhotoSource().apply {
            setPhotos((1L..5L).map { photo(it, dateTakenUtc = Instant.parse("2026-06-0${it}T12:00:00Z").toEpochMilli()) })
        }
    private val zones = flowOf(ZoneOffset.UTC)
    private val tags by lazy { TagRepositoryImpl(source, room.db.tagDao()) }
    private val albums by lazy { AlbumRepositoryImpl(source, room.db.albumDao(), DefaultTimeProvider, zones) }
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private val photos by lazy { PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, zones) }
    private val calendar by lazy {
        CalendarRepositoryImpl(room.db.photoIndexDao(), DefaultTimeProvider, zones, flowOf(Unit), flowOf(emptySet()))
    }
    private val hidden by lazy { HiddenPhotos(source) }
    private val sheets =
        PhotoSheets(NoSheets.pickAlbum) { ids, onClose -> EditTagsSheet(ids, onClose, viewModel { EditTagsViewModel(tags) }) }

    private fun openTags() {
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
                        trash = {},
                        albums = { onOpenAlbum, onOpenTag ->
                            AlbumsScreen(onOpenAlbum, onOpenTag, viewModel { AlbumsViewModel(albums) }, viewModel { TagsViewModel(tags) })
                        },
                        album = { _, _, _ -> },
                        tag = { viewedId, onOpen, onBack ->
                            TagScreen(
                                viewedId,
                                onOpen,
                                onBack,
                                sheets,
                                viewModel =
                                    viewModel {
                                        TagViewModel(createSavedStateHandle(), tags, photos, favorites, FakeGridSettings())
                                    },
                                selectionViewModel =
                                    viewModel {
                                        SelectionViewModel(createSavedStateHandle(), photos, favorites, NoTrash, hidden)
                                    },
                            )
                        },
                        cover = {},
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
                                        decoder = DrawnDecoder(),
                                    )
                                },
                            )
                        },
                    )
                }
            }
        }
        compose.onNode(hasText("앨범") and isSelectable()).performClick()
        compose.waitUntil(5_000L) { compose.onNode(tab("태그")).isDisplayed() }
        compose.onNode(tab("태그")).performClick()
    }

    /** 제목 자리의 것. 메뉴의 「앨범」과 가른다. */
    private fun tab(name: String) =
        hasText(name) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab) and isSelectable() and
            !hasTestTag("tab-Albums")

    private fun tag(
        name: String,
        vararg ids: Long,
    ) = runBlocking { tags.tag(TagPath(name), ids.toSet()) }

    private fun stored() = runBlocking { tags.tagsFlow().first() }.associate { it.path.text to it.count }

    private fun onTag(path: String) = hasContentDescription(path) and hasAnyAncestor(hasTestTag("tags"))

    private fun waitFor(matcher: SemanticsMatcher) =
        compose.waitUntil(5_000L) { compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty() }

    /** 틀리면 마지막에 저장된 것을 보인다. */
    private fun waitForStored(expected: Map<String, Int>) {
        runCatching {
            compose.waitUntil(5_000L) {
                compose.waitForIdle()
                stored() == expected
            }
        }
        stored() shouldBe expected
    }

    private fun photoOf(day: Int) = compose.onNodeWithContentDescription("2026년 6월 ${day}일 사진")

    private fun waitForPhoto(day: Int) = compose.waitUntil(5_000L) { photoOf(day).isDisplayed() }

    private fun openTag(path: String) {
        waitFor(onTag(path))
        compose.onNode(onTag(path)).performClick()
    }

    private fun manage(item: String) {
        waitFor(hasContentDescription("태그 관리"))
        compose.onNodeWithContentDescription("태그 관리").performClick()
        compose.onNodeWithText(item).performClick()
    }

    private fun inDialog(text: String) = compose.onNode(hasText(text) and hasAnyAncestor(isDialog()))

    private fun choice(path: String) = compose.onNode(hasText(path) and isToggleable())

    @Test
    fun `lower tags open and close, and an upper tag shows the photos of both once`() {
        tag("with/family", 1L, 2L)
        tag("with", 2L, 3L)
        openTags()
        waitFor(onTag("with"))
        compose.onNode(onTag("with")).assert(hasText("3장"))
        compose.onNode(onTag("with/family")).assertDoesNotExist()

        val expand = compose.onNodeWithContentDescription("with 아래의 태그")
        expand.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "접힘")).performClick()
        compose.onNode(onTag("with/family")).assert(hasText("2장")).assertIsDisplayed()
        expand.assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "펼침")).performClick()
        compose.onNode(onTag("with/family")).assertDoesNotExist()

        openTag("with")
        waitForPhoto(3)
        (1..3).forEach { photoOf(it).assertIsDisplayed() }
        photoOf(4).assertDoesNotExist()
    }

    @Test
    fun `searching finds lower tags by any part of the name`() {
        tag("with/Family", 1L)
        tag("trip", 2L)
        openTags()
        waitFor(onTag("trip"))
        compose.onNodeWithTag("search-tags").performTextInput("#FAM")
        compose.onNode(onTag("trip")).assertDoesNotExist()
        openTag("with/Family")
        waitForPhoto(1)
        photoOf(2).assertDoesNotExist()
        compose.onNodeWithContentDescription("뒤로").performClick()

        waitFor(hasTestTag("search-tags"))
        compose.onNodeWithTag("search-tags").performTextReplacement("없는 것")
        compose.onNodeWithText("찾는 태그가 없어요").assertIsDisplayed()
        compose.onNodeWithContentDescription("적은 글 지우기").performClick()
        compose.onNode(onTag("trip")).assertIsDisplayed()
    }

    @Test
    fun `looking at the albums keeps the open tags and the search`() {
        tag("with/family", 1L)
        openTags()
        waitFor(onTag("with"))
        compose.onNodeWithContentDescription("with 아래의 태그").performClick()
        compose.onNode(tab("앨범")).performClick()
        compose.onNodeWithTag("search-tags").assertDoesNotExist()
        compose.onNode(tab("태그")).performClick()
        compose.onNode(onTag("with/family")).assertIsDisplayed()

        compose.onNodeWithTag("search-tags").performTextInput("fam")
        compose.onNode(tab("앨범")).performClick()
        compose.onNode(tab("태그")).performClick()
        compose.onNodeWithTag("search-tags").assert(hasText("fam"))
        compose.onNode(onTag("with")).assertDoesNotExist()
    }

    @Test
    fun `without tags the list tells how to add one`() {
        openTags()
        waitFor(hasText("아직 태그가 없어요"))
        compose.onNodeWithContentDescription("새 앨범").assertDoesNotExist()
    }

    @Test
    fun `several tags are put on one photo and taken off in full screen`() {
        tag("trip", 1L, 2L)
        tag("with/family", 3L)
        openTags()
        openTag("trip")
        waitForPhoto(2)
        photoOf(2).performClick()
        waitFor(hasText("태그") and !isSelectable())
        compose.onNodeWithTag("edit-tags").performClick()
        waitFor(hasText("trip") and isToggleable())
        choice("trip").assertIsOn()
        choice("with/family").assertIsOff()

        // 달린 태그가 그대로 맞는 글을 적어도 새 태그가 그 위에 보인다.
        compose.onNodeWithTag("tag-name").performTextInput("tri")
        compose.onNodeWithTag("new-tag").assertIsDisplayed()
        compose.onNodeWithTag("tag-name").performTextReplacement("")

        // 쓰던 태그를 적는 동안 제안하고, 누르면 단다.
        compose.onNodeWithTag("tag-name").performTextInput("fam")
        choice("trip").assertDoesNotExist()
        choice("with/family").performClick()
        waitForStored(mapOf("trip" to 2, "with" to 2, "with/family" to 2))
        // 새 태그는 키보드의 완료로도 단다.
        compose.onNodeWithTag("tag-name").performTextInput("#sea/제주")
        compose.onNodeWithTag("tag-name").performImeAction()
        waitForStored(mapOf("sea" to 1, "sea/제주" to 1, "trip" to 2, "with" to 2, "with/family" to 2))
        waitFor(hasText("sea/제주") and isToggleable())
        choice("sea/제주").assertIsOn()

        choice("trip").performClick()
        waitForStored(mapOf("sea" to 1, "sea/제주" to 1, "trip" to 1, "with" to 2, "with/family" to 2))
        // 보던 태그에서 뗐어도 닫을 때까지는 넘겨 볼 수 있다.
        compose.onNodeWithContentDescription("시트 닫기").performSemanticsAction(SemanticsActions.OnClick)
        waitForPhoto(2)
        compose.waitUntil(5_000L) { compose.onAllNodes(isRoot()).fetchSemanticsNodes().size == 1 }
        compose.onRoot().performTouchInput { swipeLeft() }
        waitForPhoto(1)
    }

    @Test
    fun `selected photos are tagged together, and a tag on some of them says so`() {
        tag("all", 1L, 2L, 3L)
        tag("some", 1L)
        openTags()
        openTag("all")
        waitForPhoto(3)
        photoOf(1).performTouchInput { longClick() }
        photoOf(2).performClick()
        compose.onNodeWithTag("edit-tags").performClick()
        waitFor(hasText("사진 2장의 태그"))
        waitFor(hasText("some") and isToggleable())
        choice("some")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.ToggleableState, ToggleableState.Indeterminate))
            .assert(hasText("이 가운데 1장에 달려 있어요"))
            .performClick()
        waitForStored(mapOf("all" to 3, "some" to 2))
        compose.onNodeWithTag("tag-name").performTextInput("a#b")
        compose.onNodeWithText("# 은 맨 앞에만 쓸 수 있어요. 태그는 하나씩 달아 주세요.").assertIsDisplayed()
        compose.onNodeWithTag("new-tag").assertDoesNotExist()
        compose.onNodeWithTag("tag-name").performTextReplacement("new")
        compose.onNodeWithTag("new-tag").performClick()
        waitForStored(mapOf("all" to 3, "new" to 2, "some" to 2))
    }

    @Test
    fun `a tag taken off in its own grid can be put back before the sheet closes`() {
        tag("trip", 1L, 2L, 3L)
        openTags()
        openTag("trip")
        waitForPhoto(3)
        photoOf(1).performTouchInput { longClick() }
        photoOf(2).performClick()
        compose.onNodeWithTag("edit-tags").performClick()
        waitFor(hasText("trip") and isToggleable())
        choice("trip").performClick()
        waitForStored(mapOf("trip" to 1))
        compose.waitUntil(5_000L) { compose.onAllNodes(hasContentDescription("2026년 6월 1일 사진")).fetchSemanticsNodes().isEmpty() }
        choice("trip").assertIsOff().performClick()
        waitForStored(mapOf("trip" to 3))

        choice("trip").performClick()
        waitForStored(mapOf("trip" to 1))
        compose.onNodeWithContentDescription("시트 닫기").performSemanticsAction(SemanticsActions.OnClick)
        waitFor(hasText("고르기"))
        // 떠난 사진이 돌아와도 저절로 골라져 있지 않다.
        tag("trip", 1L)
        waitForPhoto(1)
        compose.onNodeWithText("고르기").assertIsDisplayed()
    }

    @Test
    fun `a photo untagged in full screen can still be turned to after the app was killed`() {
        val id = tag("trip", 1L, 2L, 3L)
        val saved = SavedStateHandle(mapOf("photoId" to 2L, "from" to OpenedFrom.Tag, "key" to "$id"))

        fun viewer() =
            ViewerViewModel(saved, photos, favorites, calendar, albums, places = FakePlaces(), tags, hidden, decoder = DrawnDecoder())

        fun ViewerViewModel.waitForPages() =
            runBlocking {
                withTimeout(5_000L) { state.first { it?.pages?.pages?.map { page -> page.id } == listOf(3L, 2L, 1L) } }
            }
        viewer().run {
            waitForPages()
            runBlocking {
                val collecting = launch { state.collect {} }
                tags.setTag(id, setOf(2L), isOn = false)
                withTimeout(5_000L) { while (saved.get<LongArray>("untagged")?.toList() != listOf(2L)) delay(10L) }
                collecting.cancel()
            }
        }
        viewer().waitForPages()
    }

    @Test
    fun `a tag is renamed, and merging says it can not be undone`() {
        tag("with/family", 1L)
        tag("people", 2L)
        openTags()
        openTag("with")
        manage("이름 바꾸기")
        val name = compose.onNode(hasSetTextAction() and hasAnyAncestor(isDialog()))
        name.performTextReplacement(" / ")
        inDialog("저장").assertIsNotEnabled()
        name.performTextReplacement("together")
        inDialog("저장").performClick()
        waitForStored(mapOf("people" to 1, "together" to 1, "together/family" to 1))
        waitFor(hasText("together"))

        manage("이름 바꾸기")
        name.performTextReplacement("People")
        inDialog("이미 있는 태그예요. 저장하면 두 태그가 합쳐지고 다시 나눌 수 없어요.").assertIsDisplayed()
        inDialog("합치기").performClick()
        waitForStored(mapOf("people" to 2, "people/family" to 1))
        waitForPhoto(2)
        photoOf(1).assertIsDisplayed()
    }

    @Test
    fun `deleting a tag tells what goes with it and leaves the photos`() {
        tag("with/family", 1L)
        tag("trip", 1L)
        openTags()
        openTag("with")
        manage("태그 지우기")
        inDialog("아래의 태그 1개도 함께 지워요. 사진은 지워지지 않고 기기에 남아요.").assertIsDisplayed()
        inDialog("태그 지우기").performClick()

        waitFor(onTag("trip"))
        waitForStored(mapOf("trip" to 1))
        compose.waitUntil(5_000L) { compose.onAllNodes(onTag("with")).fetchSemanticsNodes().isEmpty() }
        source.visibleCount shouldBe 5
    }

    @Test
    fun `a tag left without photos stays and says so`() {
        val id = tag("trip", 1L)
        runBlocking { tags.setTag(id, setOf(1L), isOn = false) }
        openTags()
        openTag("trip")
        waitFor(hasText("이 태그를 단 사진이 없어요"))
    }
}
