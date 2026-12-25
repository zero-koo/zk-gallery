package com.zerokoo.gallery.feature.grid

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.Density

/** 별을 준 사진만 모은 격자. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun FavoritesScreen(
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    pickAlbum: AlbumPicker,
    viewModel: FavoritesViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    FavoritesContent(
        state,
        onChooseDensity = viewModel::choose,
        onBack,
        viewedId,
        onOpen,
        snackbar.host,
        selection = rememberPhotoSelection(selectionViewModel, state, snackbar, pickAlbum),
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun FavoritesContent(
    state: GridUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onBack: () -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
    snackbar: SnackbarHostState? = null,
    selection: GridSelection = GridSelection.None,
) {
    GridScaffold(
        title = stringResource(R.string.favorites),
        state = state,
        onChooseDensity = onChooseDensity,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = onBack,
        snackbar = snackbar,
        selection = selection,
        whenEmpty = { Guide(message = stringResource(R.string.no_favorites)) },
    )
}
