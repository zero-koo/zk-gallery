package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.data.model.Density

/**
 * 격자가 있는 화면의 틀. [state] 가 null 이면 아직 읽는 중이다.
 * [notice] 는 사진이 있을 때 격자 위에, [whenEmpty] 는 사진이 없을 때 격자 대신 놓인다.
 */
@Composable
fun GridScaffold(
    title: String,
    state: GridUiState?,
    onChooseDensity: (Density) -> Unit,
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    whenEmpty: @Composable () -> Unit,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState? = null,
    notice: @Composable (GridUiState) -> Unit = {},
) {
    val grid = rememberLazyGridState()
    val scrolled by remember { derivedStateOf { grid.canScrollBackward } }
    TitledScreen(title, scrolled, onBack, snackbar) { barColor, listPadding ->
        when {
            state == null -> Unit
            state.items.photoCount == 0 -> whenEmpty()
            else -> {
                Column(Modifier.fillMaxWidth().background(barColor)) { notice(state) }
                PhotoGrid(
                    items = state.items,
                    density = state.density,
                    onChooseDensity = onChooseDensity,
                    state = grid,
                    barColor = barColor,
                    contentPadding = listPadding,
                    favoriteIds = state.favoriteIds,
                    viewedId = viewedId,
                    onOpen = onOpen,
                )
            }
        }
    }
}
