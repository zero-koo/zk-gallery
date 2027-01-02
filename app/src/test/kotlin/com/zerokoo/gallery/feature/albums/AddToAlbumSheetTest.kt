package com.zerokoo.gallery.feature.albums

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.lifecycle.SavedStateHandle
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class AddToAlbumSheetTest {
    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private val albums by lazy {
        val source = FakeMediaStorePhotoSource().apply { setPhotos(listOf(photo(1L), photo(2L))) }
        AlbumRepositoryImpl(source, room.db.albumDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
    }

    /** null 이면 아직 읽지 못했다. */
    private val read = MutableStateFlow<List<Album>?>(null)
    private val lateAlbums by lazy {
        object : AlbumRepository by albums {
            override fun albumsFlow() = read.filterNotNull()
        }
    }
    private var saved = SavedStateHandle()
    private lateinit var viewModel: AddToAlbumViewModel
    private var isOpen by mutableStateOf(true)
    private val told = mutableListOf<String?>()

    private val restoration by lazy { StateRestorationTester(compose) }

    private fun show(repository: AlbumRepository = albums) {
        viewModel = AddToAlbumViewModel(saved, repository)
        restoration.setContent {
            GalleryTheme {
                if (isOpen) {
                    AddToAlbumSheet(
                        photoIds = setOf(1L, 2L),
                        onClose = { added ->
                            told += added
                            isOpen = false
                        },
                    ) { viewModel }
                }
            }
        }
    }

    /** 앱이 끝났다 되살아난다. 남는 것은 Bundle 에 든 것뿐이다. */
    @Suppress("RestrictedApi") // 공개된 길로 상태를 담고 되살리려면 가짜 SavedStateRegistryOwner 를 만들어야 한다.
    private fun restart() {
        saved = SavedStateHandle.createHandle(saved.savedStateProvider().saveState(), null)
        viewModel = AddToAlbumViewModel(saved, albums)
        restoration.emulateSavedInstanceStateRestore()
    }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000L) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `a sheet that had saved tells it instead of opening again when the app comes back`() {
        val trip = runBlocking { albums.createAlbum("여행") }
        show()
        waitForText("여행")
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(5_000L) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
            viewModel.adding.value is Adding.Added
        }
        told shouldBe emptyList()
        restart()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        compose.onNodeWithText("새 앨범").assertDoesNotExist()
        told shouldBe listOf("‘여행’에 2장 넣었어요")
        runBlocking { albums.photosFlow(AlbumKey(AlbumKind.Manual, trip)).first() }.photos.days.sumOf { it.photos.size } shouldBe 2
    }

    @Test
    fun `a sheet where nothing was chosen opens again when the app comes back`() {
        runBlocking { albums.createAlbum("여행") }
        show()
        waitForText("여행")
        restart()

        waitForText("여행")
        compose.onNodeWithText("여행").performClick()
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            told == listOf("‘여행’에 2장 넣었어요")
        }
    }

    // 판이 자리를 잃는 때는 테스트의 시계에서 오지 않는다. 그것은 `:e2e` 의 addToNewAlbum 이 애니메이션을 끄고 본다.
    @Test
    fun `the sheet opens before the albums are read and lets a late one be chosen`() {
        val trip = runBlocking { albums.createAlbum("여행") }
        show(lateAlbums)
        compose.onNodeWithText("새 앨범").assertIsDisplayed()

        read.value = listOf(Album(AlbumKey(AlbumKind.Manual, trip), "여행", cover = null, count = 0, strip = emptyList()))
        waitForText("여행")
        compose.onNodeWithText("여행").assertIsDisplayed().performClick()
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            told == listOf("‘여행’에 2장 넣었어요")
        }
    }

    @Test
    fun `the sheet opens without any album`() {
        show()
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            viewModel.albums.value == emptyList<Album>()
        }

        compose.onNodeWithText("새 앨범").assertIsDisplayed()
    }

    @Test
    fun `albums that arrive while the sheet closes do not open it again`() {
        show(lateAlbums)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithContentDescription("시트 닫기").performSemanticsAction(SemanticsActions.OnClick)
        repeat(2) { compose.mainClock.advanceTimeByFrame() }
        told shouldBe emptyList()
        read.value = emptyList()
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        told shouldBe listOf(null)
    }
}
