package com.zerokoo.gallery.feature.grid

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.data.model.Density
import java.time.LocalDate

/** 달력에서 누른 날의 사진. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun DayScreen(viewedId: Long?, onOpen: (photoId: Long) -> Unit, onBack: () -> Unit, viewModel: DayViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DayContent(viewModel.date, state, viewModel::choose, onBack, viewedId, onOpen)
}

/** [date] 가 null 이면 「날짜 모름」이고, [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun DayContent(
    date: LocalDate?,
    state: GridUiState?,
    onChooseDensity: (Density) -> Unit,
    onBack: () -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
) {
    GridScaffold(
        title = date?.format(rememberDateNames()) ?: stringResource(R.string.date_unknown),
        state = state,
        onChooseDensity = onChooseDensity,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = onBack,
        whenEmpty = {
            Guide(message = stringResource(R.string.no_photos_left), action = stringResource(R.string.back), onAction = onBack)
        },
    )
}
