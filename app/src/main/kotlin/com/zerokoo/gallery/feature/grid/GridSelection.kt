package com.zerokoo.gallery.feature.grid

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.MAX_SHARED
import com.zerokoo.gallery.core.ui.shareIntent
import com.zerokoo.gallery.data.model.photoUri
import com.zerokoo.gallery.data.repository.Hidden
import kotlinx.coroutines.launch

/**
 * 격자가 보여 줄 고르기. [ids] 가 비어 있으면 고르는 중이 아니다. [gone] 은 목록에 아직 있어도 보이지 않을 사진이다.
 * [actions] 는 고르는 동안 위쪽 막대에 놓을 단추다. 화면마다 할 수 있는 일이 다르다.
 * [onSelect] 가 null 이면 고를 수 없는 격자다.
 */
class GridSelection(
    val ids: Set<Long>,
    val onSelect: ((Set<Long>) -> Unit)?,
    val onEnd: () -> Unit,
    val gone: Set<Long> = emptySet(),
    val actions: @Composable RowScope.() -> Unit,
) {
    companion object {
        val None = GridSelection(emptySet(), onSelect = null, onEnd = {}, actions = {})
    }
}

/** [state] 가 null 이면 아직 읽는 중이다. [hidden] 은 이 격자에서 가릴 것이다. [actions] 는 보이는 사진 가운데 고른 것을 받는다. */
@Composable
fun rememberSelection(
    viewModel: SelectionViewModel,
    state: GridUiState?,
    snackbar: SnackbarHostState,
    hidden: (Hidden) -> Set<Long> = Hidden::inGrids,
    actions: @Composable RowScope.(ids: Set<Long>) -> Unit,
): GridSelection {
    val selection by viewModel.state.collectAsStateWithLifecycle()
    // 다른 앱이 지웠거나 볼 수 없게 된 사진은 세지도 보내지도 않는다.
    val ids = remember(selection.ids, state?.items) {
        state?.items?.let { items -> selection.ids.filterTo(LinkedHashSet()) { items.itemOf(it) != null } } ?: selection.ids
    }
    SelectionEvents(viewModel, snackbar)
    return GridSelection(ids, viewModel::select, viewModel::end, hidden(selection.hidden)) { actions(ids) }
}

/** 보통의 격자에서 하는 고르기. 공유하고, 즐겨찾기하고, 휴지통으로 보낸다. */
@Composable
fun rememberPhotoSelection(viewModel: SelectionViewModel, state: GridUiState?, snackbar: SnackbarHostState): GridSelection {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tooMany = pluralStringResource(R.plurals.too_many_to_share, MAX_SHARED, MAX_SHARED)
    return rememberSelection(viewModel, state, snackbar) { ids ->
        PhotoActions(
            areFavorites = state != null && state.favoriteIds.containsAll(ids),
            onShare = {
                scope.launch {
                    when {
                        ids.size > MAX_SHARED -> snackbar.showSnackbar(tooMany)
                        ids.size == 1 -> ids.single().let { context.startActivity(shareIntent(photoUri(it), viewModel.mimeType(it))) }
                        else -> context.startActivity(shareIntent(ids.map(::photoUri)))
                    }
                }
            },
            onSetFavorite = { viewModel.setFavorite(ids, it) },
            onTrash = { viewModel.ask(SystemChange.Trash, ids) },
        )
    }
}

@Composable
private fun SelectionEvents(viewModel: SelectionViewModel, snackbar: SnackbarHostState) {
    val resources = LocalResources.current
    val askSystem = rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.onAnswer(it.resultCode == Activity.RESULT_OK) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SelectionEvent.Ask -> if (viewModel.onAsk()) askSystem.launch(IntentSenderRequest.Builder(event.request).build())
                is SelectionEvent.NotInTrash -> launch {
                    snackbar.showSnackbar(resources.getQuantityString(R.plurals.not_in_trash, event.count, event.count))
                }
                is SelectionEvent.Refused -> launch {
                    val (none, partly) = when (event.change) {
                        SystemChange.Trash -> R.string.not_trashed to R.string.partly_trashed
                        SystemChange.Restore -> R.string.not_restored to R.string.partly_restored
                        SystemChange.DeletePermanently, SystemChange.EmptyTrash -> R.string.not_deleted to R.string.partly_deleted
                    }
                    snackbar.showSnackbar(
                        if (event.done == 0) resources.getString(none) else resources.getString(partly, event.done, event.left),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBar(selection: GridSelection, barColor: Color) {
    TopAppBar(
        title = {
            val count = selection.ids.size
            Text(
                text = pluralStringResource(R.plurals.selected_count, count, count),
                maxLines = 1,
                // 기기의 글자를 크게 하면 단추 셋 옆에 다 들어가지 않는다.
                autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = LocalTextStyle.current.fontSize),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
        navigationIcon = { BarButton(R.drawable.ic_close, R.string.end_selection, selection.onEnd) },
        actions = selection.actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = barColor,
            actionIconContentColor = MaterialTheme.colorScheme.onSurface,
        ),
    )
}

@Composable
internal fun PhotoActions(areFavorites: Boolean, onShare: () -> Unit, onSetFavorite: (Boolean) -> Unit, onTrash: () -> Unit) {
    BarButton(R.drawable.ic_share, R.string.share, onShare)
    IconToggleButton(
        checked = areFavorites,
        onCheckedChange = onSetFavorite,
        colors = IconButtonDefaults.iconToggleButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface,
            checkedContentColor = MaterialTheme.colorScheme.tertiary,
        ),
    ) {
        Icon(
            painterResource(if (areFavorites) R.drawable.ic_favorites_selected else R.drawable.ic_favorites),
            stringResource(R.string.favorites),
        )
    }
    BarButton(R.drawable.ic_trash, R.string.move_to_trash, onTrash)
}

@Composable
internal fun BarButton(@DrawableRes icon: Int, @StringRes label: Int, onClick: () -> Unit) =
    IconButton(onClick) { Icon(painterResource(icon), stringResource(label)) }
