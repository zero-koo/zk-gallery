package com.zerokoo.gallery.feature.grid

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.MoreMenu
import com.zerokoo.gallery.core.ui.NameDialog
import com.zerokoo.gallery.core.ui.NameVerdict
import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.rememberScreenSnackbar
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.TagContents
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.model.TypedTag

/** 태그와 그 아래의 태그를 단 사진. [viewedId] 는 마지막에 전체 화면으로 본 사진이다. */
@Composable
fun TagScreen(
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
    onBack: () -> Unit,
    sheets: PhotoSheets,
    viewModel: TagViewModel = hiltViewModel(),
    selectionViewModel: SelectionViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbar = rememberScreenSnackbar()
    TagContent(
        name = viewModel.route.name,
        state = state,
        onChooseDensity = viewModel::choose,
        onBack = onBack,
        onRename = viewModel::rename,
        onDelete = viewModel::delete,
        viewedId = viewedId,
        onOpen = onOpen,
        snackbar = snackbar.host,
        selection = rememberPhotoSelection(selectionViewModel, state?.grid, snackbar, sheets),
    )
}

/** [state] 가 null 이면 아직 읽는 중이다. [name] 은 그동안의 제목이다. */
@Composable
fun TagContent(
    name: String,
    state: TagUiState?,
    onChooseDensity: (ScreenWidth, Density) -> Unit,
    onBack: () -> Unit,
    onRename: (TagPath) -> Unit,
    onDelete: () -> Unit,
    viewedId: Long? = null,
    onOpen: (photoId: Long) -> Unit = {},
    snackbar: SnackbarHostState? = null,
    selection: GridSelection = GridSelection.None,
) {
    val tag = state?.tag
    val leave by rememberUpdatedState(onBack)
    GridScaffold(
        title = tag?.path?.text ?: name,
        state = state?.grid,
        onChooseDensity = onChooseDensity,
        viewedId = viewedId,
        onOpen = onOpen,
        onBack = onBack,
        snackbar = snackbar,
        selection = selection,
        actions = { if (tag != null) ManageTag(it, tag, onRename, onDelete) },
        // 태그가 없으면 방금 지웠다.
        whenEmpty = { if (tag != null) Guide(stringResource(R.string.tag_empty)) else LaunchedEffect(Unit) { leave() } },
    )
}

private enum class ManagingTag { Name, Delete }

@Composable
private fun ManageTag(
    backdrop: Backdrop,
    tag: TagContents,
    onRename: (TagPath) -> Unit,
    onDelete: () -> Unit,
) {
    var asking by rememberSaveable { mutableStateOf<ManagingTag?>(null) }
    MoreMenu(backdrop, R.string.manage_tag) {
        Item(R.string.rename, { asking = ManagingTag.Name })
        Item(R.string.delete_tag, { asking = ManagingTag.Delete })
    }

    val done = { asking = null }
    when (asking) {
        ManagingTag.Name -> {
            RenameTagDialog(
                tag,
                onRename = { path ->
                    done()
                    onRename(path)
                },
                onDismiss = done,
            )
        }

        ManagingTag.Delete -> {
            val keeps = stringResource(R.string.delete_tag_keeps_photos)
            DeleteDialog(
                title = stringResource(R.string.delete_tag_question, tag.path.text),
                text =
                    if (tag.lowerCount == 0) {
                        keeps
                    } else {
                        pluralStringResource(R.plurals.delete_tag_with_lower, tag.lowerCount, tag.lowerCount) + " " + keeps
                    },
                confirm = stringResource(R.string.delete_tag),
                onConfirm = {
                    done()
                    onDelete()
                },
                onDismiss = done,
            )
        }

        null -> {}
    }
}

/** 전체 이름을 고친다. 빗금으로 다른 태그의 아래로 옮길 수도 있다. 있는 태그와 겹치면 단추가 「합치기」로 바뀐다. */
@Composable
private fun RenameTagDialog(
    tag: TagContents,
    onRename: (TagPath) -> Unit,
    onDismiss: () -> Unit,
) {
    val resources = LocalResources.current
    NameDialog(
        title = stringResource(R.string.rename),
        label = stringResource(R.string.tag_name),
        confirm = stringResource(R.string.save),
        onConfirm = { typed -> (TagPath.read(typed) as? TypedTag.Usable)?.let { onRename(it.path) } },
        onDismiss = onDismiss,
        name = tag.path.text,
        judge = { typed ->
            when (val read = TagPath.read(typed)) {
                TypedTag.Empty -> {
                    NameVerdict(isUsable = false)
                }

                TypedTag.MarkInside -> {
                    NameVerdict(isUsable = false, resources.getString(R.string.tag_mark_inside))
                }

                TypedTag.TooLong -> {
                    NameVerdict(
                        isUsable = false,
                        resources.getQuantityString(R.plurals.tag_too_long, TagPath.MAX_LENGTH, TagPath.MAX_LENGTH),
                    )
                }

                is TypedTag.Usable -> {
                    if (read.path.key in tag.otherKeys) {
                        NameVerdict(isUsable = true, resources.getString(R.string.tag_merges), resources.getString(R.string.merge))
                    } else {
                        NameVerdict(isUsable = true)
                    }
                }
            }
        },
    )
}
