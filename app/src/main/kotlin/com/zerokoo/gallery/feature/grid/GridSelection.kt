package com.zerokoo.gallery.feature.grid

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.MAX_SHARED
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.RemoveFromAlbumDialog
import com.zerokoo.gallery.core.ui.shareIntent
import com.zerokoo.gallery.data.model.photoUri
import com.zerokoo.gallery.data.repository.Hidden
import kotlinx.coroutines.launch

/**
 * 격자가 보여 줄 고르기. [onStart] 로 시작하면 한 장도 고르지 않은 채로 [isActive] 일 수 있다. [gone] 은 목록에 아직 있어도 보이지 않을 사진이다.
 * [actions] 는 고르는 동안 위쪽 막대에 놓을 단추다. 화면마다 할 수 있는 일이 다르다.
 * [onSelect] 가 null 이면 고를 수 없는 격자다.
 */
class GridSelection(
    val ids: Set<Long>,
    val onSelect: ((Set<Long>) -> Unit)?,
    val onStart: () -> Unit,
    val onEnd: () -> Unit,
    val gone: Set<Long> = emptySet(),
    val isActive: Boolean = ids.isNotEmpty(),
    val actions: @Composable RowScope.() -> Unit,
) {
    companion object {
        val None = GridSelection(emptySet(), onSelect = null, onStart = {}, onEnd = {}, actions = {})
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
    val ids =
        remember(selection.ids, state?.items) {
            state?.items?.let { items -> selection.ids.filterTo(LinkedHashSet()) { items.itemOf(it) != null } } ?: selection.ids
        }
    // 고를 사진이 없어지면 막대도 사라진다. 끝내지 않으면 나중에 사진이 생길 때 저절로 다시 고르는 중이 된다.
    val isPointless = selection.isStarted && state?.items?.photoCount == 0
    LaunchedEffect(isPointless) { if (isPointless) viewModel.end() }
    @Suppress("ViewModelForwarding") // 이 파일 안에서만 넘긴다.
    SelectionEvents(viewModel, snackbar)
    return GridSelection(
        ids = ids,
        onSelect = viewModel::select,
        onEnd = viewModel::end,
        gone = hidden(selection.hidden),
        isActive = ids.isNotEmpty() || selection.isStarted,
        onStart = viewModel::start,
    ) { actions(ids) }
}

private enum class Asking { Album, Remove }

/** 보통의 격자에서 하는 고르기. 공유하고, 앨범에 넣고, 즐겨찾기하고, 휴지통으로 보낸다. [onRemove] 는 내 앨범에서만 있고, 고른 사진을 앨범에서 뺀다. */
@Composable
fun rememberPhotoSelection(
    viewModel: SelectionViewModel,
    state: GridUiState?,
    snackbar: SnackbarHostState,
    pickAlbum: AlbumPicker,
    onRemove: ((Set<Long>) -> Unit)? = null,
): GridSelection {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tooMany = pluralStringResource(R.plurals.too_many_to_share, MAX_SHARED, MAX_SHARED)
    return rememberSelection(viewModel, state, snackbar) { ids ->
        // 막대 안에 두어야 고른 사진이 모두 없어질 때 함께 사라진다. 밖에 두면 다음 고르기에서 저절로 뜬다.
        var asking by rememberSaveable { mutableStateOf<Asking?>(null) }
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
            onAddToAlbum = { asking = Asking.Album },
            onRemove = onRemove?.let { { asking = Asking.Remove } },
        )
        val done = { asking = null }
        when (asking) {
            Asking.Album -> {
                pickAlbum(ids) { added ->
                    done()
                    if (added != null) scope.launch { snackbar.showSnackbar(added) }
                }
            }

            Asking.Remove -> {
                RemoveFromAlbumDialog(
                    count = ids.size,
                    onConfirm = {
                        onRemove?.invoke(ids)
                        viewModel.end()
                    },
                    onDismiss = done,
                )
            }

            null -> {}
        }
    }
}

@Composable
private fun SelectionEvents(
    viewModel: SelectionViewModel,
    snackbar: SnackbarHostState,
) {
    val resources = LocalResources.current
    val askSystem =
        rememberLauncherForActivityResult(StartIntentSenderForResult()) { viewModel.onAnswer(it.resultCode == Activity.RESULT_OK) }
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is SelectionEvent.Ask -> {
                    if (viewModel.onAsk()) askSystem.launch(IntentSenderRequest.Builder(event.request).build())
                }

                is SelectionEvent.NotInTrash -> {
                    launch {
                        snackbar.showSnackbar(resources.getQuantityString(R.plurals.not_in_trash, event.count, event.count))
                    }
                }

                is SelectionEvent.Refused -> {
                    launch {
                        val (none, partly) =
                            when (event.change) {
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
}

/** 닫기와 단추 넷 옆에 「N장 고름」이 들어가는 가장 좁은 창. */
private val AllActionsFrom = 320.dp

private val isTight @Composable get() = LocalWindowInfo.current.containerDpSize.width < AllActionsFrom

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBar(selection: GridSelection) {
    TopAppBar(
        title = {
            val count = selection.ids.size
            val selected = pluralStringResource(R.plurals.selected_count, count, count)
            Text(
                // 한국어는 낱말 가운데에서도 줄이 바뀐다.
                text = if (isTight) selected.replaceFirst(' ', '\n') else selected,
                // 기기의 글자를 크게 하면 단추 넷 옆에 다 들어가지 않는다. 두 줄이 되어도 막대가 높아지지 않게 줄 사이를 좁힌다.
                maxLines = 2,
                style = LocalTextStyle.current.copy(lineHeight = 1.2.em),
                autoSize =
                    TextAutoSize
                        .StepBased(minFontSize = if (isTight) 8.sp else 12.sp, maxFontSize = LocalTextStyle.current.fontSize),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        },
        navigationIcon = { BarButton(R.drawable.ic_close, R.string.end_selection, selection.onEnd) },
        actions = { if (selection.ids.isNotEmpty()) selection.actions(this) },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurface,
            ),
    )
}

/**
 * [onRemove] 가 있으면 단추가 막대에 다 들어가지 않아 앨범에 넣고 빼는 것을 「더 보기」에 둔다.
 * 아주 좁은 창에서는 켜졌는지 보여야 하는 즐겨찾기만 막대에 남긴다.
 */
@Composable
internal fun PhotoActions(
    areFavorites: Boolean,
    onShare: () -> Unit,
    onSetFavorite: (Boolean) -> Unit,
    onTrash: () -> Unit,
    onAddToAlbum: () -> Unit,
    onRemove: (() -> Unit)? = null,
) {
    val isTight = isTight
    if (!isTight) BarButton(R.drawable.ic_share, R.string.share, onShare)
    if (!isTight && onRemove == null) BarButton(R.drawable.ic_add_to_album, R.string.add_to_album, onAddToAlbum)
    IconToggleButton(
        checked = areFavorites,
        onCheckedChange = onSetFavorite,
        colors =
            IconButtonDefaults.iconToggleButtonColors(
                contentColor = MaterialTheme.colorScheme.onSurface,
                checkedContentColor = MaterialTheme.colorScheme.tertiary,
            ),
    ) {
        Icon(
            painterResource(if (areFavorites) R.drawable.ic_favorites_selected else R.drawable.ic_favorites),
            stringResource(R.string.favorites),
        )
    }
    if (!isTight) BarButton(R.drawable.ic_trash, R.string.move_to_trash, onTrash)
    if (isTight || onRemove != null) {
        MoreMenu(R.string.more_actions) { close ->
            if (isTight) {
                DropdownMenuItem({ Text(stringResource(R.string.share)) }, onClick = {
                    close()
                    onShare()
                })
            }
            DropdownMenuItem({ Text(stringResource(R.string.add_to_album)) }, onClick = {
                close()
                onAddToAlbum()
            })
            if (onRemove != null) {
                DropdownMenuItem({ Text(stringResource(R.string.remove_from_album)) }, onClick = {
                    close()
                    onRemove()
                })
            }
            if (isTight) {
                DropdownMenuItem({ Text(stringResource(R.string.move_to_trash)) }, onClick = {
                    close()
                    onTrash()
                })
            }
        }
    }
}

@Composable
internal fun BarButton(
    @DrawableRes icon: Int,
    @StringRes label: Int,
    onClick: () -> Unit,
) = IconButton(onClick) { Icon(painterResource(icon), stringResource(label)) }
