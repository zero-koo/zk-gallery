package com.zerokoo.gallery.feature.grid

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.data.model.Density
import kotlinx.coroutines.launch

/** 사진의 첫 화면. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun GridScreen(
    partialAccess: Boolean,
    onPickPhotos: () -> Unit,
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    viewModel: GridViewModel = hiltViewModel(),
) {
    // 고른 사진이 바뀌는 것은 앱이 멈춘 동안이라, 앞으로 올 때마다 다시 읽는다.
    val state by viewModel.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val resources = LocalResources.current
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.thumbnailWriteFailure.collect { snackbar.showSnackbar(resources.getString(R.string.thumbnails_not_saved)) }
    }

    GridContent(
        state = state,
        partialAccess = partialAccess,
        onPickPhotos = onPickPhotos,
        onChooseDensity = viewModel::choose,
        onOpenCamera = {
            try {
                context.startActivity(Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbar.showSnackbar(resources.getString(R.string.no_camera)) }
            }
        },
        viewedId = viewedId,
        onOpen = onOpen,
        snackbar = snackbar,
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GridContent(
    state: GridUiState?,
    partialAccess: Boolean,
    onPickPhotos: () -> Unit,
    onOpenCamera: () -> Unit,
    onChooseDensity: (Density) -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    val grid = rememberLazyGridState()
    // TopAppBar 의 scrollBehavior 는 손으로 넘긴 양만 센다. 되살아난 자리나 옮겨 간 자리는 모른다.
    val scrolled by remember { derivedStateOf { grid.canScrollBackward } }
    val barColor = MaterialTheme.colorScheme.run { if (scrolled) surfaceContainer else surface }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.photos)) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = barColor),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (state == null) return@Scaffold
        val direction = LocalLayoutDirection.current
        val aboveBottom = PaddingValues(
            start = padding.calculateStartPadding(direction),
            top = padding.calculateTopPadding(),
            end = padding.calculateEndPadding(direction),
        )
        Column(Modifier.padding(aboveBottom).consumeWindowInsets(aboveBottom)) {
            val count = state.items.photoCount
            when {
                count > 0 -> {
                    Column(Modifier.fillMaxWidth().background(barColor)) {
                        state.indexPercent?.let { IndexingNotice(it) }
                        if (partialAccess) PickedPhotos(count, onPickPhotos)
                    }
                    PhotoGrid(
                        items = state.items,
                        density = state.density,
                        onChooseDensity = onChooseDensity,
                        state = grid,
                        barColor = barColor,
                        contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                        favoriteIds = state.favoriteIds,
                        viewedId = viewedId,
                        onOpen = onOpen,
                    )
                }
                partialAccess -> Guide(
                    message = stringResource(R.string.no_picked_photos),
                    action = stringResource(R.string.pick_photos),
                    onAction = onPickPhotos,
                )
                else -> Guide(
                    message = stringResource(R.string.no_photos),
                    action = stringResource(R.string.open_camera),
                    onAction = onOpenCamera,
                )
            }
        }
    }
}

@Composable
private fun IndexingNotice(percent: Int) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(R.string.indexing, percent),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

@Composable
private fun PickedPhotos(count: Int, onPickPhotos: () -> Unit) {
    Row(
        modifier = Modifier.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = pluralStringResource(R.plurals.picked_photos, count, count),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f, fill = false),
        )
        TextButton(onClick = onPickPhotos, contentPadding = PaddingValues(horizontal = 4.dp)) {
            Text(stringResource(R.string.change_picked_photos))
        }
    }
}
