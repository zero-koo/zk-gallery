package com.zerokoo.gallery.feature.grid

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.data.model.Density

/**
 * 격자가 있는 화면의 틀. [state] 가 null 이면 아직 읽는 중이다.
 * [onOpen] 이 null 이면 누를 때 열지 않고 고른다. [actions] 는 사진이 있을 때 위쪽 막대에 놓는다.
 * [notice] 는 사진이 있을 때 격자 위에, [whenEmpty] 는 사진이 없을 때 격자 대신 놓인다.
 */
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
    actions: @Composable RowScope.() -> Unit = {},
    notice: @Composable (GridUiState) -> Unit = {},
) {
    val shown = remember(state, selection.gone) { state?.copy(items = state.items.without(selection.gone)) }
    val grid = rememberLazyGridState()
    val scrolled by remember { derivedStateOf { grid.canScrollBackward } }
    val selecting = selection.ids.isNotEmpty()
    val width = currentScreenWidth()
    BackHandler(enabled = selecting, onBack = selection.onEnd)
    TitledScreen(
        title,
        scrolled,
        onBack,
        snackbar,
        actions,
        bar = if (selecting) { barColor -> SelectionBar(selection, barColor) } else null,
    ) { barColor, listPadding ->
        when {
            shown == null -> {
                Unit
            }

            shown.items.photoCount == 0 -> {
                whenEmpty()
            }

            else -> {
                Column(Modifier.fillMaxWidth().background(barColor)) { notice(shown) }
                PhotoGrid(
                    items = shown.items,
                    density = shown.densities[width],
                    choices = Density.choices(width),
                    onChooseDensity = { onChooseDensity(width, it) },
                    state = grid,
                    barColor = barColor,
                    contentPadding = listPadding,
                    favoriteIds = shown.favoriteIds,
                    expiresUtc = shown.expiresUtc,
                    viewedId = viewedId,
                    onOpen = onOpen,
                    selectedIds = selection.ids,
                    onSelect = selection.onSelect,
                )
            }
        }
    }
}
