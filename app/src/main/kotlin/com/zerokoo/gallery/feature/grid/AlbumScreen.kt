package com.zerokoo.gallery.feature.grid

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.AlbumNameDialog
import com.zerokoo.gallery.core.ui.AlbumPicker
import com.zerokoo.gallery.core.ui.CancelButton
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.Density

/** 앨범의 격자에서 갈 수 있는 곳. [onShowPhotos] 는 빈 앨범에 넣을 사진을 보러 간다. */
class AlbumLinks(
    val onBack: () -> Unit,
    val onShowPhotos: () -> Unit,
    val onPickCover: () -> Unit,
)

/** [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun AlbumScreen(
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    links: AlbumLinks,
    pickAlbum: AlbumPicker,
    viewModel: AlbumViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    AlbumContent(
        route = viewModel.route,
        state = state,
        onChooseDensity = viewModel::choose,
        links = links,
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        viewedId = viewedId,
        onOpen = onOpen,
        snackbar = snackbar.host,
        selection =
            rememberPhotoSelection(
                selectionViewModel,
                state?.grid,
                snackbar,
                pickAlbum,
                viewModel::remove.takeIf { viewModel.route.kind == AlbumKind.Manual },
            ),
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. */
@Composable
fun AlbumContent(
    route: AlbumRoute,
    state: AlbumUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    links: AlbumLinks,
    onRename: (name: String) -> Unit,
    onDelete: () -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
    snackbar: SnackbarHostState? = null,
    selection: GridSelection = GridSelection.None,
) {
    val album = state?.album
    val isManual = route.kind == AlbumKind.Manual
    val name = album?.name ?: route.name ?: stringResource(R.string.album_without_name)
    GridScaffold(
        title = name,
        state = state?.grid,
        onChooseDensity = onChooseDensity,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = links.onBack,
        snackbar = snackbar,
        selection = selection,
        actions = { if (isManual && album != null) ManageMenu(name, onRename, links.onPickCover.takeIf { album.count > 0 }, onDelete) },
        whenEmpty = {
            when {
                !isManual -> Guide(stringResource(R.string.no_photos_left), stringResource(R.string.back), links.onBack)

                album != null -> Guide(stringResource(R.string.album_empty), stringResource(R.string.show_photos), links.onShowPhotos)

                // 방금 지웠다.
                else -> LaunchedEffect(Unit) { links.onBack() }
            }
        },
    )
}

private enum class Managing { Name, Delete }

/** [onPickCover] 가 null 이면 고를 사진이 없다. */
@Composable
private fun ManageMenu(
    name: String,
    onRename: (String) -> Unit,
    onPickCover: (() -> Unit)?,
    onDelete: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf<Managing?>(null) }

    MoreMenu(R.string.manage_album) { close ->
        DropdownMenuItem({ Text(stringResource(R.string.rename)) }, onClick = {
            close()
            asking = Managing.Name
        })
        if (onPickCover != null) {
            DropdownMenuItem({ Text(stringResource(R.string.pick_cover)) }, onClick = {
                close()
                onPickCover()
            })
        }
        DropdownMenuItem({ Text(stringResource(R.string.delete_album)) }, onClick = {
            close()
            asking = Managing.Delete
        })
    }

    val done = { asking = null }
    when (asking) {
        Managing.Name -> {
            AlbumNameDialog(
                title = stringResource(R.string.rename),
                confirm = stringResource(R.string.save),
                onConfirm = { typed ->
                    done()
                    onRename(typed)
                },
                onDismiss = done,
                name = name,
            )
        }

        Managing.Delete -> {
            AlertDialog(
                onDismissRequest = done,
                title = {
                    // 긴 이름이 사진은 남는다는 글과 단추를 밀어내지 않게 한다.
                    Text(
                        stringResource(R.string.delete_album_question, name),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                text = { Text(stringResource(R.string.delete_album_keeps_photos)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            done()
                            onDelete()
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.delete_album)) }
                },
                dismissButton = { CancelButton(done) },
            )
        }

        null -> {}
    }
}
