package com.zerokoo.gallery.feature.grid

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.core.ui.PhotoActionBar
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.SPANISH
import com.zerokoo.gallery.support.TODAY
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
import com.zerokoo.gallery.support.photosByDay
import com.zerokoo.gallery.support.photosOn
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
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalRoborazziApi::class)
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class GridScreenshotTest(
    private val name: String,
    private val qualifiers: String,
    private val fontScale: Float,
    private val case: Case,
) {
    enum class Screen { Photos, Day, Favorites, Trash }

    /** [scrollTo] 는 처음에 넘겨 둘 자리다. [fastScroll] 이면 손잡이를 끄는 채로 찍는다. */
    enum class Case(
        val state: GridUiState,
        val scrollTo: Int = 0,
        val fastScroll: Boolean = false,
        val screen: Screen = Screen.Photos,
        val selected: Set<Long> = emptySet(),
    ) {
        Top(GridUiState(GridItems(PHOTOS), favoriteIds = setOf(87L, 86L))),
        Scrolled(GridUiState(GridItems(PHOTOS)), scrollTo = 9),
        TwoColumns(GridUiState(GridItems(PHOTOS), Densities(Density.Two, Density.Two)), scrollTo = 9),
        EightColumns(GridUiState(GridItems(PHOTOS), Densities(Density.Six, Density.Eight), favoriteIds = setOf(60L, 57L)), scrollTo = 9),
        FastScroll(GridUiState(GridItems(YEAR)), scrollTo = 9, fastScroll = true),
        Selecting(GridUiState(GridItems(PHOTOS), favoriteIds = setOf(87L, 86L)), selected = setOf(90L, 88L, 87L, 84L, 83L)),
        SelectingSix(
            GridUiState(GridItems(PHOTOS), Densities(Density.Six, Density.Six), favoriteIds = setOf(76L, 72L)),
            selected = (75L..78L).toSet(),
        ),
        SelectingDay(GridUiState(GridItems(DAY)), screen = Screen.Day, selected = setOf(3L)),
        LongDay(GridUiState(GridItems(LONG_DAY)), scrollTo = 1_500),
        Unknown(GridUiState(GridItems(UNKNOWN))),
        Indexing(GridUiState(GridItems(PHOTOS), indexPercent = 42)),
        Empty(GridUiState(GridItems(photosByDay()))),
        Day(GridUiState(GridItems(DAY)), screen = Screen.Day),
        DayEmpty(GridUiState(GridItems(photosByDay())), screen = Screen.Day),
        Favorites(GridUiState(GridItems(STARRED), favoriteIds = (1L..9L).toSet()), screen = Screen.Favorites),
        Trash(GridUiState(GridItems(STARRED), expiresUtc = EXPIRES), screen = Screen.Trash),
        TrashSix(
            GridUiState(
                GridItems(PHOTOS),
                Densities(Density.Six, Density.Six),
                expiresUtc = (1L..90L).associateWith { EXPIRES.getValue(9L) },
            ),
            screen = Screen.Trash,
        ),
        SelectingTrash(GridUiState(GridItems(STARRED), expiresUtc = EXPIRES), screen = Screen.Trash, selected = setOf(9L, 7L)),
        TrashEmpty(GridUiState(GridItems(photosByDay())), screen = Screen.Trash),
        FavoritesEmpty(GridUiState(GridItems(photosByDay())), screen = Screen.Favorites),
    }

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
            ).around(DrawnPhotos(broken = setOf(BROKEN)))
            .around(compose)

    @Test
    fun grid() {
        val selection =
            GridSelection(case.selected, onSelect = {}, onStart = {}, onEnd = {}) { backdrop ->
                PhotoActionBar(
                    backdrop,
                    isFavorite = case.state.favoriteIds.containsAll(case.selected),
                    onShare = {},
                    onSetFavorite = {},
                    onAddToAlbum = {},
                    onEditTags = {},
                    onTrash = {},
                )
            }
        val trashSelection =
            GridSelection(case.selected, onSelect = {}, onStart = {}, onEnd = {}) { TrashActions(it, onRestore = {}, onDelete = {}) }
        compose.setContent {
            GalleryTheme {
                PlaceholderApp(
                    day = { onBack ->
                        DayContent(LocalDate.of(2026, 6, 28), case.state, onChooseDensity = { _, _ -> }, onBack, selection = selection)
                    },
                    favorites = { onBack -> FavoritesContent(case.state, onChooseDensity = { _, _ -> }, onBack, selection = selection) },
                    trash = { onBack -> TrashContent(case.state, onChooseDensity = { _, _ -> }, onBack, selection = trashSelection) },
                    photos = {
                        GridContent(
                            state = case.state,
                            partialAccess = false,
                            onPickPhotos = {},
                            onOpenCamera = {},
                            onChooseDensity = { _, _ -> },
                            selection = if (case.screen == Screen.Photos) selection else GridSelection.None,
                        )
                    },
                )
            }
        }
        when (case.screen) {
            Screen.Photos -> {}

            Screen.Day -> {
                press(RuntimeEnvironment.getApplication().getString(R.string.calendar))
                press("open 2026-01-14")
            }

            Screen.Favorites -> {
                press("더보기")
                press("즐겨찾기")
            }

            Screen.Trash -> {
                press(RuntimeEnvironment.getApplication().getString(R.string.more))
                press(RuntimeEnvironment.getApplication().getString(R.string.trash))
            }
        }
        if (case.scrollTo > 0) compose.onNode(hasScrollToIndexAction()).performScrollToIndex(case.scrollTo)
        compose.waitForIdle()
        if (case.fastScroll) dragHandle()
        captureScreenRoboImage("src/test/snapshots/grid-$name.png")
    }

    private fun press(text: String) =
        compose.onNode((hasText(text) or hasContentDescription(text)) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)

    private fun dragHandle() {
        compose.mainClock.autoAdvance = false
        compose.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp(durationMillis = 100) }
        compose.mainClock.advanceTimeBy(500L)
        compose.onNodeWithTag("fast-scroller").performTouchInput {
            down(center)
            moveBy(Offset(0f, 900f))
        }
        compose.mainClock.advanceTimeBy(500L)
    }

    companion object {
        /** 한 장뿐인 날, 줄이 덜 찬 날, 화면보다 긴 날이 섞여 있다. 오늘 사진이 있고 달이 바뀐다. */
        private val PHOTOS =
            photosOn(
                TODAY to 6,
                LocalDate.of(2026, 6, 27) to 1,
                LocalDate.of(2026, 6, 25) to 8,
                LocalDate.of(2026, 5, 31) to 1,
                LocalDate.of(2026, 5, 30) to 1,
                LocalDate.of(2026, 5, 9) to 3,
                LocalDate.of(2026, 5, 2) to 70,
            )

        /** 여행을 다녀온 하루. 넘기는 동안 날짜가 따라온다. */
        private val LONG_DAY =
            photosOn(LocalDate.of(2025, 12, 24) to 2, LocalDate.of(2025, 12, 20) to 3_000, LocalDate.of(2025, 12, 1) to 1)
        private val UNKNOWN = photosOn(null to 5, TODAY to 3, LocalDate.of(2026, 6, 1) to 9)
        private val YEAR = photosByDay(*(12 downTo 1).map { YearMonth.of(2025, it) to 40 }.toTypedArray(), perDay = 7)
        private val DAY = photosByDay(YearMonth.of(2026, 6) to 14, perDay = 14)
        private val STARRED = photosByDay(YearMonth.of(2026, 6) to 4, YearMonth.of(2026, 3) to 5, perDay = 3)

        /** 아홉 장 가운데 한 장은 지워질 때를 모른다. */
        private val EXPIRES =
            (1L..8L).associateWith { Instant.parse("2026-07-21T12:00:00Z").toEpochMilli() + it * 86_400_000L } +
                (9L to Instant.parse("2026-12-28T12:00:00Z").toEpochMilli()) - 3L
        private const val BROKEN = 84L

        @JvmStatic
        @Parameters(name = "{0}")
        fun cases(): List<Array<Any>> =
            listOf(
                arrayOf("phone-light", "$PHONE-notnight-420dpi", 1f, Case.Top),
                arrayOf("phone-dark", "$PHONE-night-420dpi", 1f, Case.Scrolled),
                arrayOf("folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Top),
                arrayOf("folded-dark", "$FOLDED-night-420dpi", 1f, Case.Scrolled),
                arrayOf("unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Scrolled),
                arrayOf("unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Top),
                arrayOf("phone-two", "$PHONE-notnight-420dpi", 1f, Case.TwoColumns),
                arrayOf("unfolded-eight", "$UNFOLDED-notnight-420dpi", 1f, Case.EightColumns),
                arrayOf("phone-fast-scroll", "$PHONE-notnight-420dpi", 1f, Case.FastScroll),
                arrayOf("unfolded-fast-scroll", "$UNFOLDED-night-420dpi", 1f, Case.FastScroll),
                arrayOf("folded-long-day", "$FOLDED-notnight-420dpi", 1f, Case.LongDay),
                arrayOf("unfolded-long-day", "$UNFOLDED-notnight-420dpi", 1f, Case.LongDay),
                arrayOf("unknown-date", "$PHONE-notnight-420dpi", 1f, Case.Unknown),
                arrayOf("indexing", "$PHONE-notnight-420dpi", 1f, Case.Indexing),
                arrayOf("empty", "$PHONE-notnight-420dpi", 1f, Case.Empty),
                arrayOf("day-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Day),
                arrayOf("day-folded-dark", "$FOLDED-night-420dpi", 1f, Case.Day),
                arrayOf("day-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Day),
                arrayOf("day-empty", "$PHONE-notnight-420dpi", 1f, Case.DayEmpty),
                arrayOf("favorites-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Favorites),
                arrayOf("favorites-phone-dark", "$PHONE-night-420dpi", 1f, Case.Favorites),
                arrayOf("favorites-folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Favorites),
                arrayOf("favorites-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Favorites),
                arrayOf("favorites-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Favorites),
                arrayOf("favorites-empty", "$PHONE-notnight-420dpi", 1f, Case.FavoritesEmpty),
                arrayOf("trash-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Trash),
                arrayOf("trash-phone-dark", "$PHONE-night-420dpi", 1f, Case.Trash),
                arrayOf("trash-folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Trash),
                arrayOf("trash-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.Trash),
                arrayOf("trash-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Trash),
                arrayOf("trash-six", "$PHONE-notnight-420dpi", 1f, Case.TrashSix),
                arrayOf("trash-selecting", "$PHONE-notnight-420dpi", 1f, Case.SelectingTrash),
                arrayOf("trash-selecting-unfolded", "$UNFOLDED-night-420dpi", 1f, Case.SelectingTrash),
                arrayOf("trash-selecting-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.SelectingTrash),
                arrayOf("trash-empty", "$PHONE-notnight-420dpi", 1f, Case.TrashEmpty),
                arrayOf("trash-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Trash),
                arrayOf("day-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Day),
                arrayOf("selecting-phone-light", "$PHONE-notnight-420dpi", 1f, Case.Selecting),
                arrayOf("selecting-phone-dark", "$PHONE-night-420dpi", 1f, Case.Selecting),
                arrayOf("selecting-folded-light", "$FOLDED-notnight-420dpi", 1f, Case.Selecting),
                arrayOf("selecting-unfolded-light", "$UNFOLDED-notnight-420dpi", 1f, Case.SelectingSix),
                arrayOf("selecting-unfolded-dark", "$UNFOLDED-night-420dpi", 1f, Case.Selecting),
                arrayOf("selecting-day", "$PHONE-notnight-420dpi", 1f, Case.SelectingDay),
                arrayOf("selecting-large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Selecting),
                arrayOf("selecting-popup", "ko-rKR-w228dp-h400dp-notnight-420dpi", 1f, Case.Selecting),
                arrayOf("selecting-popup-large-text", "en-w228dp-h400dp-notnight-420dpi", 2f, Case.Selecting),
                arrayOf("selecting-large-text-spanish", SPANISH, 2f, Case.Selecting),
                arrayOf("trash-selecting-large-text-spanish", SPANISH, 2f, Case.SelectingTrash),
                arrayOf("rtl-phone", "${PHONE.inRtl()}-notnight-420dpi", 1f, Case.FastScroll),
                arrayOf("rtl-unfolded", "${UNFOLDED.inRtl()}-night-420dpi", 1f, Case.Selecting),
                arrayOf("rtl-dates", "${PHONE.inRtl()}-notnight-420dpi", 1f, Case.Top),
                arrayOf("large-text-dates", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Top),
                arrayOf("large-text-unknown", "$PHONE-notnight-420dpi", 2f, Case.Unknown),
                arrayOf("large-text-unknown-japanese", "ja-rJP-w411dp-h914dp-notnight-420dpi", 2f, Case.Unknown),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Indexing),
            )
    }
}
