package com.zerokoo.gallery.feature.grid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.DateShape
import com.zerokoo.gallery.core.ui.GallerySnackbarHost
import com.zerokoo.gallery.core.ui.GiveMenuRoom
import com.zerokoo.gallery.core.ui.GlassTextButton
import com.zerokoo.gallery.core.ui.LocalMenuSpace
import com.zerokoo.gallery.core.ui.MenuRoom
import com.zerokoo.gallery.core.ui.TitleBar
import com.zerokoo.gallery.core.ui.abovePhoto
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.floatingBottomMargin
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.heldWhileCovered
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.data.model.Density

/** 보고 있는 달을 적는 곳. */
enum class MonthPlace {
    /** 달이 화면의 제목이다. */
    Title,

    /** 앨범의 이름 같은 제목 아래에 작게 적는다. */
    UnderTitle,

    /** 제목이 이미 날짜라 달도 날짜도 적지 않는다. */
    TitleIsDate,
}

/**
 * 격자가 있는 화면의 틀. 사진은 제목 뒤로 지나간다. [state] 가 null 이면 아직 읽는 중이다.
 * [title] 은 [month] 가 [MonthPlace.Title] 이면 보일 사진이 없을 때만 쓴다.
 * [onOpen] 이 null 이면 누를 때 열지 않고 고른다. [actions] 는 제목 옆의 단추이고 받은 것 위에 뜬다.
 * [notice] 는 사진이 있을 때 제목 아래에, [whenEmpty] 는 사진이 없을 때 격자 대신 놓인다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GridScaffold(
    title: String,
    state: GridUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    viewedId: Long?,
    onOpen: ((photoId: Long) -> Unit)?,
    whenEmpty: @Composable () -> Unit,
    selection: GridSelection,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    month: MonthPlace = MonthPlace.UnderTitle,
    actions: @Composable RowScope.(Backdrop) -> Unit = {},
    notice: @Composable (GridUiState) -> Unit = {},
) {
    val shown = remember(state, selection.gone) { state?.copy(items = state.items.without(selection.gone)) }
    val withPhotos = shown?.takeIf { it.items.photoCount > 0 }
    val grid = rememberLazyGridState()
    val backdrop = rememberBackdrop()
    val width = currentScreenWidth()
    val selecting = selection.isActive && withPhotos != null
    BackHandler(enabled = selecting, onBack = selection.onEnd)
    val insets = ScaffoldDefaults.contentWindowInsets.heldWhileCovered()
    val showsActions = selecting && selection.ids.isNotEmpty()
    var actionsHeight by remember { mutableIntStateOf(0) }
    val actionsSpace = if (showsActions) floatingBottomMargin + with(LocalDensity.current) { actionsHeight.toDp() } + 12.dp else 0.dp
    GiveMenuRoom(if (selecting) MenuRoom.None else MenuRoom.Full)
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            Column(Modifier.abovePhoto()) {
                if (selecting) {
                    SelectionBar(backdrop, selection)
                } else {
                    val seen = if (withPhotos != null && month != MonthPlace.TitleIsDate) seenMonth(withPhotos.items, grid) else null
                    TitleBar(
                        title = if (month == MonthPlace.Title) seen ?: title else title,
                        backdrop = backdrop,
                        under = seen.takeIf { month == MonthPlace.UnderTitle },
                        onBack = onBack,
                    ) {
                        actions(backdrop)
                        // 누르면 바로 고르는 격자에는 시작하는 단추가 필요 없다.
                        if (selection.onSelect != null && onOpen != null && withPhotos != null) {
                            GlassTextButton(backdrop, stringResource(R.string.select), selection.onStart, Modifier.testTag("select"))
                        }
                    }
                }
                if (withPhotos != null) {
                    // 글이 사진 위에 놓이지 않게 바탕을 깐다.
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface)
                            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal)),
                    ) { notice(withPhotos) }
                }
            }
        },
        snackbarHost = { snackbar?.let { GallerySnackbarHost(it) } },
        contentWindowInsets = insets.union(WindowInsets(bottom = maxOf(LocalMenuSpace.current, actionsSpace))),
    ) { padding ->
        if (withPhotos == null) {
            Box(Modifier.fillMaxSize().backdropSource(backdrop).background(MaterialTheme.colorScheme.surface)) {
                if (shown != null) Box(Modifier.padding(padding).consumeWindowInsets(padding)) { whenEmpty() }
            }
        } else {
            PhotoGrid(
                items = withPhotos.items,
                density = withPhotos.densities[width],
                choices = Density.choices(width),
                onChooseDensity = { onChooseDensity(width, it) },
                state = grid,
                backdrop = backdrop,
                contentPadding = padding,
                favoriteIds = withPhotos.favoriteIds,
                expiresUtc = withPhotos.expiresUtc,
                viewedId = viewedId,
                onOpen = onOpen,
                showsDates = month != MonthPlace.TitleIsDate,
                selection = selection,
            )
            if (showsActions) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(insets.only(WindowInsetsSides.Horizontal))
                            .padding(bottom = floatingBottomMargin),
                ) { Box(Modifier.onSizeChanged { actionsHeight = it.height }) { selection.bottomBar(backdrop) } }
            }
        }
    }
}

/** 「12월」. 올해가 아니면 「2025년 12월」이다. */
@Composable
private fun seenMonth(
    items: GridItems,
    grid: LazyGridState,
): String {
    val month by remember(items, grid) { derivedStateOf { items.monthAt(grid) } }
    val isThisYear = month?.year == items.photos.today.year
    return month.name(if (isThisYear) rememberDateNames(DateShape.MonthOnly) else rememberDateNames(DateShape.Month))
}
