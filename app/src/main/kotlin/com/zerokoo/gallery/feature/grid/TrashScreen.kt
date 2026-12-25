package com.zerokoo.gallery.feature.grid

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.CancelButton
import com.zerokoo.gallery.core.ui.GlassTextButton
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.IgnoreCoveredTouches
import com.zerokoo.gallery.core.ui.PillAction
import com.zerokoo.gallery.core.ui.PillBar
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.Hidden

/** 휴지통의 격자. 기기가 지운 사진은 열어 볼 수 없으므로 누르면 고른다. */
@Composable
fun TrashScreen(
    onBack: () -> Unit,
    viewModel: TrashViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle(minActiveState = Lifecycle.State.RESUMED)
    val snackbar = rememberScreenSnackbar()
    val resources = LocalResources.current
    LaunchedEffect(viewModel) {
        viewModel.expiringSoon.collect {
            snackbar.show(resources.getQuantityString(R.plurals.expiring_soon, it, it), duration = SnackbarDuration.Long)
        }
    }

    var deleting by rememberSaveable { mutableStateOf<SystemChange?>(null) }
    val selection =
        rememberSelection(selectionViewModel, state, snackbar, Hidden::inTrash) { backdrop, ids ->
            TrashActions(
                backdrop,
                onRestore = { selectionViewModel.ask(SystemChange.Restore, ids) },
                onDelete = { deleting = SystemChange.DeletePermanently },
            )
        }
    TrashContent(
        state,
        onChooseDensity = viewModel::choose,
        onBack,
        onEmpty = { deleting = SystemChange.EmptyTrash },
        snackbar = snackbar.host,
        selection = selection,
    )

    val change = deleting ?: return
    val items = state?.items ?: return
    // 창에 적힌 사진과 지우는 사진이 같아야 하므로, 다시 묻지 않고 여기서 센 것을 그대로 넘긴다.
    val ids = if (change == SystemChange.EmptyTrash) items.without(selection.gone).photoIds() else selection.ids
    if (ids.isEmpty()) {
        LaunchedEffect(Unit) { deleting = null }
    } else {
        DeleteDialog(
            all = change == SystemChange.EmptyTrash,
            count = ids.size,
            onDelete = {
                deleting = null
                selectionViewModel.ask(change, ids)
            },
            onDismiss = { deleting = null },
        )
    }
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun TrashContent(
    state: GridUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onBack: () -> Unit,
    onEmpty: () -> Unit = {},
    snackbar: SnackbarHostState? = null,
    selection: GridSelection = GridSelection.None,
) {
    GridScaffold(
        title = stringResource(R.string.trash),
        state = state,
        onChooseDensity = onChooseDensity,
        viewedId = null,
        onOpen = null,
        onBack = onBack,
        snackbar = snackbar,
        selection = selection,
        actions = { backdrop ->
            if (state != null &&
                state.items.photos.days
                    .any { day -> day.photos.any { it.mediaStoreId !in selection.gone } }
            ) {
                GlassTextButton(backdrop, stringResource(R.string.empty_trash), onEmpty)
            }
        },
        whenEmpty = { Guide(message = stringResource(R.string.no_trashed_photos)) },
    )
}

@Composable
internal fun TrashActions(
    backdrop: Backdrop,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) = PillBar(
    backdrop,
    listOf(
        PillAction(R.drawable.ic_restore, stringResource(R.string.restore), modifier = Modifier.testTag("restore"), onClick = onRestore),
        PillAction(R.drawable.ic_delete_forever, stringResource(R.string.delete_permanently), onClick = onDelete),
    ),
)

/** 완전히 지우기 전에 앱이 먼저 묻는다. [all] 이면 휴지통을 비운다. */
@Composable
internal fun DeleteDialog(
    all: Boolean,
    count: Int,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (all) stringResource(R.string.empty_trash_question) else pluralStringResource(R.plurals.delete_question, count, count),
                style = MaterialTheme.typography.titleLarge,
            )
        },
        text = {
            IgnoreCoveredTouches()
            Text(pluralStringResource(if (all) R.plurals.empty_trash_warning else R.plurals.delete_warning, count, count))
        },
        confirmButton = {
            TextButton(onDelete, colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)) {
                Text(stringResource(R.string.delete_permanently))
            }
        },
        dismissButton = { CancelButton(onDismiss) },
    )
}
