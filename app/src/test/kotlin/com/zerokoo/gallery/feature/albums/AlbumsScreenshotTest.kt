package com.zerokoo.gallery.feature.albums

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureRoboImage
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.PhotoActionBar
import com.zerokoo.gallery.core.ui.RemoveFromAlbumDialog
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.STRIP_PHOTOS
import com.zerokoo.gallery.feature.grid.AlbumContent
import com.zerokoo.gallery.feature.grid.AlbumRoute
import com.zerokoo.gallery.feature.grid.AlbumUiState
import com.zerokoo.gallery.feature.grid.CoverContent
import com.zerokoo.gallery.feature.grid.GridItems
import com.zerokoo.gallery.feature.grid.GridSelection
import com.zerokoo.gallery.feature.grid.GridUiState
import com.zerokoo.gallery.feature.grid.RemoveMenu
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
import com.zerokoo.gallery.support.photosByDay
import com.zerokoo.gallery.support.screenRule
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
import java.time.YearMonth

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class AlbumsScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val case: Case,
) {
    enum class Case { List, Scrolled, NoAlbums, Choosing, Naming, Album, Selecting, Removing, Empty, Deleting, Cover }

    private val compose = screenRule()

    @get:Rule
    val rules: RuleChain =
        RuleChain
            .outerRule(
                object : ExternalResource() {
                    override fun before() {
                        RuntimeEnvironment.setQualifiers(qualifiers)
                        RuntimeEnvironment.setFontScale(fontScale)
                    }
                },
            ).around(DrawnPhotos())
            .around(compose)

    @Test
    fun albums() {
        val listed = if (case == Case.NoAlbums) DEVICE.take(1) else MINE + DEVICE
        val photos = GridUiState(GridItems(if (case == Case.Empty) photosByDay() else PHOTOS))
        val state = AlbumUiState(if (case == Case.Empty) TRIP.copy(cover = null, count = 0) else TRIP, photos)
        if (case == Case.Removing) {
            compose.setContent { GalleryTheme { RemoveFromAlbumDialog(count = 3, onConfirm = {}, onDismiss = {}) } }
            compose.onNode(isDialog()).captureRoboImage("src/test/snapshots/albums-$name.png")
            return
        }
        if (case == Case.Choosing) {
            compose.setContent {
                GalleryTheme {
                    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) { AlbumChoices(MINE, onNew = {}, onChoose = {}) }
                }
            }
            compose.onRoot().captureRoboImage("src/test/snapshots/albums-$name.png")
            return
        }
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(
                    albums = { onOpenAlbum, onOpenTag -> AlbumsContent(listed, onOpenAlbum, onOpenTag, onCreate = {}, tags = { null }) },
                    album = { links ->
                        AlbumContent(
                            route = AlbumRoute(AlbumKind.Manual, TRIP.key.id, TRIP.name),
                            state,
                            onChooseDensity = { _, _ -> },
                            links,
                            onRename = {},
                            onDelete = {},
                            selection = if (case == Case.Selecting) SELECTION else GridSelection.None,
                        )
                    },
                    cover = { onBack -> CoverContent(state, onChooseDensity = { _, _ -> }, onPick = {}, onBack) },
                )
            }
        }
        press(RuntimeEnvironment.getApplication().getString(R.string.albums), inMenu = true)
        if (case == Case.Scrolled) compose.onNode(hasScrollToIndexAction()).performScrollToIndex(3)
        if (case == Case.Naming) compose.onNodeWithContentDescription("새 앨범").performSemanticsAction(SemanticsActions.OnClick)
        if (case >= Case.Album) press(TRIP.name!!)
        if (case >= Case.Deleting) compose.onNodeWithContentDescription("앨범 관리").performSemanticsAction(SemanticsActions.OnClick)
        if (case == Case.Deleting) press("앨범 지우기")
        if (case == Case.Cover) press("표지 고르기")
        compose.waitForIdle()

        val file = "src/test/snapshots/albums-$name.png"
        // 창이 둘이면 뜬 창만 찍는다(AGENTS.md 의 함정).
        if (case == Case.Naming || case == Case.Deleting) {
            compose.onNode(isDialog()).captureRoboImage(file)
        } else {
            captureScreenRoboImage(file)
        }
    }

    private fun press(
        text: String,
        inMenu: Boolean = false,
    ) {
        val node = if (inMenu) compose.onNode(hasText(text) and isSelectable()) else compose.onNodeWithText(text)
        node.performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    companion object {
        private val PHOTOS = photosByDay(YearMonth.of(2026, 6) to 8, YearMonth.of(2026, 5) to 12, perDay = 5)

        private fun album(
            kind: AlbumKind,
            id: Long,
            name: String?,
            count: Int,
        ) = Album(
            key = AlbumKey(kind, id),
            name,
            cover = GridPhoto(id, 0L, 0L).takeIf { count > 0 },
            count,
            hasChosenCover = kind == AlbumKind.Manual && count > 0,
            strip = List(minOf(count, STRIP_PHOTOS)) { GridPhoto(id + it * 100L, 0L, 0L) },
        )

        private val SELECTION =
            GridSelection(
                ids = setOf(20L, 18L, 17L),
                onSelect = {},
                onStart = {},
                onEnd = {},
                more = { RemoveMenu(it, count = 3, onRemove = {}) },
                bottomBar = { backdrop ->
                    PhotoActionBar(
                        backdrop = backdrop,
                        isFavorite = false,
                        onShare = {},
                        onSetFavorite = {},
                        onAddToAlbum = {},
                        onEditTags = {},
                        onTrash = {},
                    )
                },
            )
        private val TRIP = album(AlbumKind.Manual, 11L, "제주 여행", 20)
        private val MINE =
            listOf(
                TRIP,
                album(AlbumKind.Manual, 12L, "새로 만든 앨범", 0),
                album(AlbumKind.Manual, 13L, "할머니 댁에서 온 가족이 모여 찍은 오래된 사진", 1_234),
            )
        private val DEVICE =
            listOf(
                album(AlbumKind.System, 21L, "Camera", 5_210),
                album(AlbumKind.System, 22L, "Screenshots", 318),
                album(AlbumKind.System, 23L, null, 1),
            )

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, Case.List),
                arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, Case.List),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, Case.List),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", 1f, Case.List),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.List),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.List),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.List),
                arrayOf("large-text-spanish", SPANISH, 2f, Case.List),
                arrayOf("scrolled-dark", "$PHONE-night-420dpi", 1f, Case.Scrolled),
                arrayOf("rtl-phone", "${PHONE.inRtl()}-notnight-420dpi", 1f, Case.List),
                arrayOf("rtl-unfolded", "${UNFOLDED.inRtl()}-night-420dpi", 1f, Case.List),
                arrayOf("none", "$PHONE-notnight-420dpi", 1f, Case.NoAlbums),
                arrayOf("choosing", "$PHONE-notnight-420dpi", 1f, Case.Choosing),
                arrayOf("choosing-folded", "$FOLDED-notnight-420dpi", 1f, Case.Choosing),
                arrayOf("choosing-unfolded", "$UNFOLDED-notnight-420dpi", 1f, Case.Choosing),
                arrayOf("choosing-dark-large-text", "en-w360dp-h800dp-night-420dpi", 2f, Case.Choosing),
                arrayOf("naming", "$PHONE-notnight-420dpi", 1f, Case.Naming),
                arrayOf("naming-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.Naming),
                arrayOf("naming-low", "ko-rKR-w411dp-h380dp-notnight-420dpi", 1f, Case.Naming),
                arrayOf("naming-popup", "ko-rKR-w228dp-h400dp-night-420dpi", 1f, Case.Naming),
                arrayOf("album-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Album),
                arrayOf("album-folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Album),
                arrayOf("album-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Album),
                arrayOf("album-selecting", "$PHONE-notnight-420dpi", 1f, Case.Selecting),
                arrayOf("album-selecting-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.Selecting),
                arrayOf("album-removing", "$PHONE-notnight-420dpi", 1f, Case.Removing),
                arrayOf("album-empty", "$PHONE-notnight-420dpi", 1f, Case.Empty),
                arrayOf("album-deleting", "$PHONE-notnight-420dpi", 1f, Case.Deleting),
                arrayOf("album-deleting-dark", "$PHONE-night-420dpi", 1f, Case.Deleting),
                arrayOf("album-cover", "$PHONE-notnight-420dpi", 1f, Case.Cover),
                arrayOf("album-cover-folded", "$FOLDED-notnight-420dpi", 1f, Case.Cover),
                arrayOf("album-cover-unfolded", "$UNFOLDED-notnight-420dpi", 1f, Case.Cover),
            )
    }
}
