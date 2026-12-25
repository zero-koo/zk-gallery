package com.zerokoo.gallery.feature.grid

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.FittingText
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.MAX_SHARED
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.PhotoActionBar
import com.zerokoo.gallery.core.ui.RemoveFromAlbumDialog
import com.zerokoo.gallery.core.ui.ScreenSnackbar
import com.zerokoo.gallery.core.ui.TitleHeight
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.shareIntent
import com.zerokoo.gallery.data.model.photoUri
import com.zerokoo.gallery.data.repository.Hidden
import kotlinx.coroutines.launch

/**
 * 격자가 보여 줄 고르기. [onStart] 로 시작하면 한 장도 고르지 않은 채로 [isActive] 일 수 있다. [gone] 은 목록에 아직 있어도 보이지 않을 사진이다.
 * [bottomBar] 는 한 장이라도 고른 동안 메뉴 대신 아래에 뜨는 단추이고, [more] 는 오른쪽 위에 뜨는 단추다. 화면마다 할 수 있는 일이 다르다.
 * [onSelect] 가 null 이면 고를 수 없는 격자다.
 */
class GridSelection(
    val ids: Set<Long>,
    val onSelect: ((Set<Long>) -> Unit)?,
    val onStart: () -> Unit,
    val onEnd: () -> Unit,
    val gone: Set<Long> = emptySet(),
    val isActive: Boolean = ids.isNotEmpty(),
    val more: @Composable (Backdrop) -> Unit = {},
    val bottomBar: @Composable (Backdrop) -> Unit,
) {
    companion object {
        val None = GridSelection(emptySet(), onSelect = null, onStart = {}, onEnd = {}, bottomBar = {})
    }
}

/** [state] 가 null 이면 아직 읽는 중이다. [hidden] 은 이 격자에서 가릴 것이다. [bottomBar] 와 [more] 는 보이는 사진 가운데 고른 것을 받는다. */
@Composable
fun rememberSelection(
    viewModel: SelectionViewModel,
    state: GridUiState?,
    snackbar: ScreenSnackbar,
    hidden: (Hidden) -> Set<Long> = Hidden::inGrids,
    more: @Composable (Backdrop, ids: Set<Long>) -> Unit = { _, _ -> },
    bottomBar: @Composable (Backdrop, ids: Set<Long>) -> Unit,
): GridSelection {
    val selection by viewModel.state.collectAsStateWithLifecycle()
    // 다른 앱이 지웠거나 볼 수 없게 된 사진은 세지도 보내지도 않는다.
    val ids =
        remember(selection.ids, state?.items) {
            state?.items?.let { items -> selection.ids.filterTo(LinkedHashSet()) { items.itemOf(it) != null } } ?: selection.ids
        }
    // 고를 사진이 없어지면 단추도 사라진다. 끝내지 않으면 나중에 사진이 생길 때 저절로 다시 고르는 중이 된다.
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
        more = { more(it, ids) },
    ) { bottomBar(it, ids) }
}

/** 보통의 격자에서 하는 고르기. 공유하고, 앨범에 넣고, 즐겨찾기하고, 휴지통으로 보낸다. [onRemove] 는 내 앨범에서만 있고, 고른 사진을 앨범에서 뺀다. */
@Composable
fun rememberPhotoSelection(
    viewModel: SelectionViewModel,
    state: GridUiState?,
    snackbar: ScreenSnackbar,
    pickAlbum: AlbumPicker,
    onRemove: ((Set<Long>) -> Unit)? = null,
): GridSelection {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val tooMany = pluralStringResource(R.plurals.too_many_to_share, MAX_SHARED, MAX_SHARED)
    return rememberSelection(
        viewModel,
        state,
        snackbar,
        more = { backdrop, ids ->
            if (onRemove != null) {
                RemoveMenu(backdrop, ids.size) {
                    onRemove(ids)
                    viewModel.end()
                }
            }
        },
    ) { backdrop, ids ->
        // 단추와 함께 두어야 고른 사진이 모두 없어질 때 함께 사라진다. 밖에 두면 다음 고르기에서 저절로 뜬다.
        var addingToAlbum by rememberSaveable { mutableStateOf(false) }
        PhotoActionBar(
            backdrop,
            isFavorite = state != null && state.favoriteIds.containsAll(ids),
            onShare = {
                scope.launch {
                    when {
                        ids.size > MAX_SHARED -> snackbar.show(tooMany)
                        ids.size == 1 -> ids.single().let { context.startActivity(shareIntent(photoUri(it), viewModel.mimeType(it))) }
                        else -> context.startActivity(shareIntent(ids.map(::photoUri)))
                    }
                }
            },
            onSetFavorite = { viewModel.setFavorite(ids, it) },
            onTrash = { viewModel.ask(SystemChange.Trash, ids) },
            onAddToAlbum = { addingToAlbum = true },
        )
        if (addingToAlbum) {
            pickAlbum(ids) { added ->
                addingToAlbum = false
                if (added != null) snackbar.show(added)
            }
        }
    }
}

@Composable
private fun SelectionEvents(
    viewModel: SelectionViewModel,
    snackbar: ScreenSnackbar,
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
                    snackbar.show(resources.getQuantityString(R.plurals.not_in_trash, event.count, event.count))
                }

                is SelectionEvent.Refused -> {
                    val (none, partly) =
                        when (event.change) {
                            SystemChange.Trash -> R.string.not_trashed to R.string.partly_trashed
                            SystemChange.Restore -> R.string.not_restored to R.string.partly_restored
                            SystemChange.DeletePermanently, SystemChange.EmptyTrash -> R.string.not_deleted to R.string.partly_deleted
                        }
                    snackbar.show(
                        if (event.done == 0) resources.getString(none) else resources.getString(partly, event.done, event.left),
                    )
                }
            }
        }
    }
}

/** 고르는 동안 제목 대신 뜨는 닫기와 「N장 고름」. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SelectionBar(
    backdrop: Backdrop,
    selection: GridSelection,
) {
    val isTight = LocalWindowInfo.current.containerDpSize.width < RoomyFrom
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {}
                .windowInsetsPadding(TopAppBarDefaults.windowInsets)
                .height(TitleHeight)
                .padding(horizontal = if (isTight) 8.dp else 16.dp),
    ) {
        GlassButton(backdrop, R.drawable.ic_close, stringResource(R.string.end_selection), onClick = selection.onEnd)
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Glass(backdrop, BarButton / 2) {
                val count = selection.ids.size
                Box(Modifier.height(BarButton).padding(horizontal = if (isTight) 12.dp else 24.dp), contentAlignment = Alignment.Center) {
                    FittingText(
                        pluralStringResource(R.plurals.selected_count, count, count),
                        MaterialTheme.typography.titleMedium,
                        Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        }
        // 단추가 없어도 자리를 남겨 「N장 고름」이 가운데에 있게 한다.
        Box(Modifier.size(BarButton)) { if (selection.ids.isNotEmpty()) selection.more(backdrop) }
    }
}

private val BarButton = 52.dp

/** 이보다 좁은 창에서는 「N장 고름」의 자리를 넓히려고 둘레를 줄인다. */
private val RoomyFrom = 320.dp

/** 내 앨범에서만 있는 「앨범에서 빼기」. 휴지통과 헷갈리지 않게 떨어뜨려 글로 적는다. */
@Composable
internal fun RemoveMenu(
    backdrop: Backdrop,
    count: Int,
    onRemove: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf(false) }
    MoreMenu(backdrop, R.string.more_actions) { Item(R.string.remove_from_album, { asking = true }) }
    if (asking) RemoveFromAlbumDialog(count, onConfirm = onRemove, onDismiss = { asking = false })
}
