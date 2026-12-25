package com.zerokoo.gallery.feature.grid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar

/** 지도에서 고른 묶음의 사진. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun PlaceScreen(
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    pickAlbum: AlbumPicker,
    viewModel: PlaceViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    GridScaffold(
        title = stringResource(R.string.photos_taken_here),
        state = state,
        onChooseDensity = viewModel::choose,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = onBack,
        snackbar = snackbar.host,
        selection = rememberPhotoSelection(selectionViewModel, state, snackbar, pickAlbum),
        whenEmpty = {
            Guide(message = stringResource(R.string.no_photos_left), action = stringResource(R.string.back), onAction = onBack)
        },
    )
}
