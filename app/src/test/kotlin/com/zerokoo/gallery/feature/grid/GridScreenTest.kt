package com.zerokoo.gallery.feature.grid

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pinch
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ApplicationProvider
import coil3.disk.DiskCache
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.image.ThumbnailCache
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FakeGridSettings
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.NoAlbumPicker
import com.zerokoo.gallery.support.NoTrash
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.photosByDay
import com.zerokoo.gallery.support.screenRule
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import okio.FileSystem
import okio.ForwardingFileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.Sink
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w411dp-h914dp-420dpi")
class GridScreenTest {
    @get:Rule(order = 0)
    val drawn = DrawnPhotos()

    @get:Rule(order = 0)
    val room = InMemoryRoomRule()

    @get:Rule(order = 1)
    val compose = screenRule()

    private var picks = 0
    private var cameras = 0

    private val index =
        object : IndexRepository {
            override val firstIndexPercent = MutableStateFlow<Int?>(null)
            var started = 0

            override suspend fun startFirstIndex() {
                started++
            }

            override val rebuildPercent = MutableStateFlow<Int?>(null)

            override suspend fun rebuild() = true
        }
    private val failingDisk =
        DiskCache
            .Builder()
            .fileSystem(
                object : ForwardingFileSystem(FileSystem.SYSTEM) {
                    override fun sink(
                        file: Path,
                        mustCreate: Boolean,
                    ): Sink = throw IOException("ENOSPC")
                },
            ).directory(File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "full").toOkioPath())
            .maxSizeBytes(1_000_000L)
            .build()
    private val thumbnails = ThumbnailCache(failingDisk)

    private val settings = FakeGridSettings()

    private val source = FakeMediaStorePhotoSource().apply { setPhotos((1L..3L).map { photo(it) }) }
    private val photos by lazy { PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC)) }
    private val hidden by lazy { HiddenPhotos(source) }
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private val viewModel by lazy { GridViewModel(photos, index, favorites, settings, thumbnails) }
    private val selecting by lazy { SelectionViewModel(SavedStateHandle(), photos, favorites, NoTrash, hidden) }

    private fun show(
        count: Int,
        partialAccess: Boolean,
    ) = compose.setContent {
        GalleryTheme {
            GridContent(
                GridUiState(GridItems(if (count == 0) photosByDay() else photosByDay(YearMonth.of(2026, 6) to count, perDay = 60))),
                partialAccess,
                onPickPhotos = { picks++ },
                onOpenCamera = { cameras++ },
                onChooseDensity = { _, _ -> },
            )
        }
    }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000L) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun `picked photos are read again every time the screen comes back to the front`() {
        source.allowOnly(1L, 2L)
        compose.setContent {
            GalleryTheme {
                GridScreen(
                    partialAccess = true,
                    onPickPhotos = {},
                    viewedId = null,
                    onOpen = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        waitForText("고른 사진 2장 ·")

        // 시스템의 권한 창은 앱을 멈추기만 한다.
        compose.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        source.allowOnly()
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)

        waitForText("아직 고른 사진이 없어요")
    }

    @Test
    fun `photos added while another screen is open do not move the place that was being seen`() {
        source.setPhotos((1L..300L).map { photo(it, dateTakenUtc = it * 86_400_000L) })
        var open by mutableStateOf(true)
        compose.setContent {
            val screens = rememberSaveableStateHolder()
            GalleryTheme {
                if (open) {
                    screens.SaveableStateProvider("photos") {
                        GridScreen(
                            partialAccess = false,
                            onPickPhotos = {},
                            viewedId = null,
                            onOpen = {},
                            pickAlbum = NoAlbumPicker,
                            viewModel,
                            selectionViewModel = selecting,
                        )
                    }
                }
            }
        }
        val grid = compose.onNode(hasScrollToIndexAction())
        compose.waitUntil(5_000L) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }
        grid.performScrollToIndex(200)
        val seen = firstPhoto()

        open = false
        compose.waitForIdle()
        source.setPhotos((1L..900L).map { photo(it, dateTakenUtc = it * 86_400_000L) })
        open = true
        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            viewModel.state.value
                ?.items
                ?.photoCount == 900
        }
        compose.waitForIdle()

        firstPhoto() shouldBe seen
    }

    @Test
    fun `a photo trashed elsewhere in the app is not in the list that was kept from before`() {
        source.setPhotos((1L..3L).map { photo(it, dateTakenUtc = it * 86_400_000L) })
        var open by mutableStateOf(true)
        compose.setContent {
            if (open) {
                GalleryTheme {
                    GridScreen(
                        partialAccess = false,
                        onPickPhotos = {},
                        viewedId = null,
                        onOpen = {},
                        pickAlbum = NoAlbumPicker,
                        viewModel,
                        selectionViewModel = selecting,
                    )
                }
            }
        }
        val trashed = compose.onNode(hasContentDescription("1970년 1월 3일 사진"))
        compose.waitUntil(5_000L) { trashed.runCatching { assertExists() }.isSuccess }
        open = false
        compose.waitForIdle()

        hidden.onTrashed(listOf(2L))
        source.failsToAnswer = true
        open = true

        compose.waitForIdle()
        trashed.assertDoesNotExist()
        compose.onNode(hasContentDescription("1970년 1월 2일 사진")).assertExists()
    }

    /** 화면 맨 위 사진이 읽는 날짜와 높이. 사진마다 날짜가 다르다. */
    private fun firstPhoto(): Pair<String, Float> =
        compose
            .onAllNodes(hasContentDescription("사진", substring = true))
            .fetchSemanticsNodes()
            .filter { it.positionInRoot.y + it.size.height > 0 }
            .minWith(compareBy({ it.positionInRoot.y }, { it.positionInRoot.x }))
            .let { it.config[SemanticsProperties.ContentDescription].single() to it.positionInRoot.y }

    @Test
    fun `the notice shows how far the first index is and leaves when it is done`() {
        compose.setContent {
            GalleryTheme {
                GridScreen(
                    partialAccess = false,
                    onPickPhotos = {},
                    viewedId = null,
                    onOpen = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        compose.waitForIdle()
        index.started shouldBe 1

        index.firstIndexPercent.value = 42
        waitForText("색인 만드는 중 42%")

        index.firstIndexPercent.value = null
        compose.waitUntil(5_000L) { compose.onAllNodesWithText("색인", substring = true).fetchSemanticsNodes().isEmpty() }
    }

    @Test
    fun `pinching the grid sets the density`() {
        compose.setContent {
            GalleryTheme {
                GridScreen(
                    partialAccess = false,
                    onPickPhotos = {},
                    viewedId = null,
                    onOpen = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        compose.waitUntil(5_000L) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            pinch(center - Offset(0f, 200f), center - Offset(0f, 300f), center + Offset(0f, 200f), center + Offset(0f, 300f))
        }

        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            settings.densities.value == Densities(narrow = Density.Three)
        }
    }

    @Test
    @Config(qualifiers = "$UNFOLDED-420dpi")
    fun `pinching a wide grid sets the density of wide screens only`() {
        compose.setContent {
            GalleryTheme {
                GridScreen(
                    partialAccess = false,
                    onPickPhotos = {},
                    viewedId = null,
                    onOpen = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        compose.waitUntil(5_000L) { compose.onAllNodes(hasScrollToIndexAction()).fetchSemanticsNodes().isNotEmpty() }

        compose.onNode(hasScrollToIndexAction()).performTouchInput {
            pinch(center - Offset(0f, 200f), center - Offset(0f, 300f), center + Offset(0f, 200f), center + Offset(0f, 300f))
        }

        compose.waitUntil(5_000L) {
            compose.waitForIdle()
            settings.densities.value == Densities(wide = Density.Four)
        }
    }

    @Test
    fun `a full disk is told once`() {
        compose.setContent {
            GalleryTheme {
                GridScreen(
                    partialAccess = false,
                    onPickPhotos = {},
                    viewedId = null,
                    onOpen = {},
                    pickAlbum = NoAlbumPicker,
                    viewModel,
                    selectionViewModel = selecting,
                )
            }
        }
        val bitmap = createBitmap(4, 4)
        val message = "저장 공간이 모자라"

        thumbnails.write("a", bitmap)
        compose.waitUntil(5_000L) { compose.onAllNodesWithText(message, substring = true).fetchSemanticsNodes().isNotEmpty() }
        compose.waitUntil(20_000L) { compose.onAllNodesWithText(message, substring = true).fetchSemanticsNodes().isEmpty() }

        thumbnails.write("b", bitmap)
        compose.mainClock.advanceTimeBy(1_000L)
        compose.onNodeWithText(message, substring = true).assertDoesNotExist()
    }

    @Test
    fun `full access has nothing to change`() {
        show(count = 3, partialAccess = false)
        compose.onNodeWithText("바꾸기").assertDoesNotExist()
    }

    @Test
    fun `without photos the camera can be opened`() {
        show(count = 0, partialAccess = false)
        compose.onNodeWithText("아직 사진이 없어요").assertExists()
        compose.onNodeWithText("카메라 열기").performClick()
        cameras shouldBe 1
    }

    @Test
    fun `partial access shows how many photos are picked and lets them be changed`() {
        show(count = 1234, partialAccess = true)
        compose.onNodeWithText("고른 사진 1,234장 ·").assertExists()
        compose.onNodeWithText("바꾸기").performClick()
        picks shouldBe 1
    }

    @Test
    fun `partial access without picked photos asks to pick some`() {
        show(count = 0, partialAccess = true)
        compose.onNodeWithText("아직 고른 사진이 없어요").assertExists()
        compose.onNodeWithText("사진 고르기").performClick()
        picks shouldBe 1
    }
}
