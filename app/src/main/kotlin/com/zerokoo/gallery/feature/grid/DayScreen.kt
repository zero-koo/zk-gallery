package com.zerokoo.gallery.feature.grid

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.Density
import java.time.LocalDate

/** 달력에서 누른 날의 사진. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun DayScreen(
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    pickAlbum: AlbumPicker,
    viewModel: DayViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    DayContent(
        date = viewModel.date,
        state,
        onChooseDensity = viewModel::choose,
        onBack,
        viewedId,
        onOpen,
        snackbar = snackbar.host,
        selection = rememberPhotoSelection(selectionViewModel, state, snackbar, pickAlbum),
    )
}

/** [date] 가 null 이면 「날짜 모름」이고, [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun DayContent(
    date: LocalDate?,
    state: GridUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onBack: () -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
    snackbar: SnackbarHostState? = null,
    selection: GridSelection = GridSelection.None,
) {
    GridScaffold(
        title = date?.format(rememberDateNames()) ?: stringResource(R.string.date_unknown),
        state = state,
        onChooseDensity = onChooseDensity,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = onBack,
        snackbar = snackbar,
        selection = selection,
        month = MonthPlace.TitleIsDate,
        whenEmpty = {
            Guide(message = stringResource(R.string.no_photos_left), action = stringResource(R.string.back), onAction = onBack)
        },
    )
}
