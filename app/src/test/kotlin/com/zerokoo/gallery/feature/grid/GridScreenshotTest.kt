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
import com.zerokoo.gallery.app.PlaceholderApp
import com.zerokoo.gallery.core.theme.GalleryTheme
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.support.DrawnPhotos
import com.zerokoo.gallery.support.FOLDED
import com.zerokoo.gallery.support.PHONE
import com.zerokoo.gallery.support.UNFOLDED
import com.zerokoo.gallery.support.inRtl
import com.zerokoo.gallery.support.photosByMonth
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
        Scrolled(GridUiState(GridItems(PHOTOS)), scrollTo = 14),
        TwoColumns(GridUiState(GridItems(PHOTOS), Densities(Density.Two, Density.Two)), scrollTo = 14),
        EightColumns(GridUiState(GridItems(PHOTOS), Densities(Density.Six, Density.Eight), favoriteIds = setOf(60L, 57L)), scrollTo = 14),
        FastScroll(GridUiState(GridItems(YEAR)), scrollTo = 14, fastScroll = true),
        Selecting(GridUiState(GridItems(PHOTOS), favoriteIds = setOf(87L, 86L)), selected = setOf(90L, 88L, 87L, 84L, 83L)),
        SelectingSix(
            GridUiState(GridItems(PHOTOS), Densities(Density.Six, Density.Six), favoriteIds = setOf(76L, 72L)),
            selected = (75L..78L).toSet(),
        ),
        SelectingDay(GridUiState(GridItems(DAY, hasHeaders = false)), screen = Screen.Day, selected = setOf(3L)),
        Indexing(GridUiState(GridItems(PHOTOS), indexPercent = 42)),
        Empty(GridUiState(GridItems(photosByMonth()))),
        Day(GridUiState(GridItems(DAY, hasHeaders = false)), screen = Screen.Day),
        DayEmpty(GridUiState(GridItems(photosByMonth(), hasHeaders = false)), screen = Screen.Day),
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
        TrashEmpty(GridUiState(GridItems(photosByMonth())), screen = Screen.Trash),
        FavoritesEmpty(GridUiState(GridItems(photosByMonth())), screen = Screen.Favorites),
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
            GridSelection(case.selected, onSelect = {}, onEnd = {}) {
                PhotoActions(
                    areFavorites = case.state.favoriteIds.containsAll(case.selected),
                    onShare = {},
                    onSetFavorite = {},
                    onTrash = {},
                    onAddToAlbum = {},
                )
            }
        val trashSelection = GridSelection(case.selected, onSelect = {}, onEnd = {}) { TrashActions(onRestore = {}, onDelete = {}) }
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
                            case.state,
                            partialAccess = false,
                            onPickPhotos = {},
                            onOpenCamera = {},
                            onChooseDensity = { _, _ -> },
                            selection = selection,
                        )
                    },
                )
            }
        }
        when (case.screen) {
            Screen.Photos -> {
                Unit
            }

            Screen.Day -> {
                press(if (qualifiers.startsWith("en")) "Calendar" else "달력")
                press("open 2026-01-14")
            }

            Screen.Favorites -> {
                press("더보기")
                press("즐겨찾기")
            }

            Screen.Trash -> {
                press(if (qualifiers.startsWith("en")) "More" else "더보기")
                press(if (qualifiers.startsWith("en")) "Trash" else "휴지통")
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
        private val PHOTOS =
            photosByMonth(
                null to 2,
                YearMonth.of(2026, 6) to 8,
                YearMonth.of(2026, 5) to 40,
                YearMonth.of(2026, 4) to 40,
            )
        private val YEAR = photosByMonth(*(12 downTo 1).map { YearMonth.of(2025, it) to 40 }.toTypedArray())
        private val DAY = photosByMonth(YearMonth.of(2026, 6) to 14)
        private val STARRED = photosByMonth(YearMonth.of(2026, 6) to 4, YearMonth.of(2026, 3) to 5)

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
                arrayOf("rtl-phone", "${PHONE.inRtl()}-notnight-420dpi", 1f, Case.FastScroll),
                arrayOf("rtl-unfolded", "${UNFOLDED.inRtl()}-night-420dpi", 1f, Case.Selecting),
                arrayOf("large-text", "en-w360dp-h800dp-notnight-420dpi", 2f, Case.Indexing),
            )
    }
}
