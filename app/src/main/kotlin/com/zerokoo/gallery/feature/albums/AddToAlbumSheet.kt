package com.zerokoo.gallery.feature.albums

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.AlbumNameDialog
import com.zerokoo.gallery.data.model.Album
import kotlinx.coroutines.launch
import java.util.UUID

/** [photoIds] 를 넣을 내 앨범을 고르거나 새로 만든다. 넣었으면 알릴 글을 [onClose] 에 준다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToAlbumSheet(
    photoIds: Set<Long>,
    onClose: (added: String?) -> Unit,
    viewModelFor: @Composable (sheetId: String) -> AddToAlbumViewModel = { hiltViewModel(key = it) },
) {
    val viewModel = viewModelFor(rememberSaveable { UUID.randomUUID().toString() })
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val resources = LocalResources.current
    val adding by viewModel.adding.collectAsStateWithLifecycle()
    var naming by rememberSaveable { mutableStateOf(false) }

    val latestOnClose by rememberUpdatedState(onClose)

    // 판이 닫히는 사이에 접고 펴거나 앱이 되살아나면 판을 다시 열지 않고 알리기만 한다.
    val isAlreadySaved = remember { adding is Adding.Added }
    LaunchedEffect(adding) {
        val (name, count) = adding as? Adding.Added ?: return@LaunchedEffect
        // 닫히는 판을 손으로 잡으면 hide 만 취소된다. 따로 띄워 그때도 알린다.
        if (!isAlreadySaved) launch { sheet.hide() }.join()
        latestOnClose(
            if (count == 0) {
                resources.getString(R.string.already_in_album, name)
            } else {
                resources.getQuantityString(R.plurals.added_to_album, count, count, name)
            },
        )
    }
    if (isAlreadySaved) return

    // 판이 다 열리는 순간에 앨범이 와 높이가 바뀌면 Material 이 새 자리를 잃는다. 앨범이 화면 밖에 남고 끌어 올릴 수도 없다.
    // 애니메이션을 끈 기기에서 자주 그렇다. 앨범까지 놓인 다음 프레임에 다시 연다. 닫는 중이면 둔다.
    val isRead = albums != null
    LaunchedEffect(isRead) {
        if (!isRead) return@LaunchedEffect
        withFrameNanos {}
        if (sheet.targetValue == SheetValue.Expanded) sheet.show()
    }

    ModalBottomSheet(onDismissRequest = { if (adding == Adding.Choosing) onClose(null) }, sheetState = sheet) {
        AlbumChoices(
            albums = albums,
            onNew = { if (adding == Adding.Choosing) naming = true },
            onChoose = { viewModel.add(it, photoIds) },
        )
    }
    if (naming) {
        AlbumNameDialog(
            title = stringResource(R.string.new_album),
            confirm = stringResource(R.string.create_and_add),
            onConfirm = { name ->
                naming = false
                viewModel.addToNew(name, photoIds)
            },
            onDismiss = { naming = false },
        )
    }
}

/** [albums] 가 null 이면 아직 읽는 중이다. */
@Composable
fun AlbumChoices(
    albums: List<Album>?,
    onNew: () -> Unit,
    onChoose: (Album) -> Unit,
) {
    val coverSize = ThumbnailSize.forCell(with(LocalDensity.current) { 56.dp.roundToPx() })
    LazyColumn(contentPadding = PaddingValues(bottom = 8.dp)) {
        item {
            Text(
                text = stringResource(R.string.add_to_album),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp).semantics { heading() },
            )
        }
        item { Choice(stringResource(R.string.new_album), count = null, onNew) { IconCover(R.drawable.ic_add) } }
        items(albums.orEmpty(), key = { it.key.id }) { album ->
            Choice(album.name.orEmpty(), album.count, onClick = { onChoose(album) }) {
                album.cover?.let { Cover(it, coverSize) } ?: IconCover(R.drawable.ic_photos)
            }
        }
    }
}

@Composable
private fun Choice(
    name: String,
    count: Int?,
    onClick: () -> Unit,
    cover: @Composable () -> Unit,
) {
    ListItem(
        headlineContent = { Text(name, maxLines = 2, overflow = TextOverflow.Ellipsis) },
        supportingContent = count?.let { { Text(pluralStringResource(R.plurals.photo_count, it, it)) } },
        leadingContent = { Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.medium)) { cover() } },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(role = Role.Button, onClick = onClick),
    )
}
