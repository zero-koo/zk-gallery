package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.data.model.Density

/** 내 앨범의 격자에서 누른 사진을 표지로 정하고 돌아간다. */
@Composable
fun CoverScreen(
    onBack: () -> Unit,
    viewModel: CoverViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CoverContent(
        state = state,
        onChooseDensity = viewModel::choose,
        onPick = { photoId -> viewModel.setCover(photoId, onSaved = onBack) },
        onBack = onBack,
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. [onPick] 이 null 을 받으면 저절로 정해지는 표지로 돌아간다. */
@Composable
fun CoverContent(
    state: AlbumUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onPick: (photoId: Long?) -> Unit,
    onBack: () -> Unit,
) {
    GridScaffold(
        title = stringResource(R.string.pick_cover),
        state = state?.grid,
        onChooseDensity = onChooseDensity,
        viewedId = null,
        onOpen = onPick,
        onBack = onBack,
        selection = GridSelection.None,
        notice = {
            val isChosen = state?.album?.hasChosenCover == true
            Row(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(if (isChosen) R.string.cover_chosen else R.string.cover_automatic),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (isChosen) {
                    TextButton(onClick = { onPick(null) }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(stringResource(R.string.cover_back_to_automatic))
                    }
                }
            }
        },
        whenEmpty = { Guide(stringResource(R.string.no_photos_left), stringResource(R.string.back), onBack) },
    )
}
