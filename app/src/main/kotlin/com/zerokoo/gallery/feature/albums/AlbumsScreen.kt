package com.zerokoo.gallery.feature.albums

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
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
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.AlbumNameDialog
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri

/** 좁은 휴대폰에서 두 열, 펼친 폴드에서 네 열이 된다. */
private val CoverMinWidth = 144.dp

/** 목록에 둘 묶음. [kinds] 의 차례대로 놓인다. */
private enum class Shown(@param:StringRes val label: Int, val kinds: List<AlbumKind>) {
    All(R.string.albums_all, listOf(AlbumKind.Manual, AlbumKind.System)),
    System(R.string.albums_system, listOf(AlbumKind.System)),
    Manual(R.string.albums_manual, listOf(AlbumKind.Manual)),
}

private val AlbumKind.title: Int
    @StringRes get() = when (this) {
        AlbumKind.Manual -> R.string.albums_manual
        AlbumKind.System -> R.string.albums_system
    }

private enum class ItemType { Header, Album }

/** [onOpen] 은 연 앨범과 그 이름을 받는다. 새로 만든 앨범도 바로 연다. */
@Composable
fun AlbumsScreen(onOpen: (AlbumKey, name: String?) -> Unit, viewModel: AlbumsViewModel = hiltViewModel()) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    AlbumsContent(
        albums = albums,
        onOpen = onOpen,
        onCreate = { name -> viewModel.create(name) { id -> onOpen(AlbumKey(AlbumKind.Manual, id), name) } },
    )
}

/** [albums] 가 null 이면 아직 읽는 중이다. */
@Composable
fun AlbumsContent(albums: List<Album>?, onOpen: (AlbumKey, name: String?) -> Unit, onCreate: (name: String) -> Unit) {
    val grid = rememberLazyGridState()
    val scrolled by remember { derivedStateOf { grid.canScrollBackward } }
    var shown by rememberSaveable { mutableStateOf(Shown.All) }
    var naming by rememberSaveable { mutableStateOf(false) }

    TitledScreen(stringResource(R.string.albums), scrolled) { barColor, listPadding ->
        if (albums == null) return@TitledScreen
        KindChips(shown, onShow = { shown = it }, Modifier.background(barColor))
        val coverSize = ThumbnailSize.forCell(with(LocalDensity.current) { 200.dp.roundToPx() })
        LazyVerticalGrid(
            columns = GridCells.Adaptive(CoverMinWidth),
            state = grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp + listPadding.calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            for (kind in shown.kinds) {
                val ofKind = albums.filter { it.key.kind == kind }
                if (kind == AlbumKind.System && ofKind.isEmpty() && shown == Shown.All) continue
                item(key = kind.name, span = { GridItemSpan(maxLineSpan) }, contentType = ItemType.Header) {
                    Text(
                        text = stringResource(kind.title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp).semantics { heading() },
                    )
                }
                if (kind == AlbumKind.Manual) {
                    item(key = "new", contentType = ItemType.Album) {
                        AlbumTile(stringResource(R.string.new_album), count = null, onClick = { naming = true }) { IconCover(R.drawable.ic_add) }
                    }
                }
                if (kind == AlbumKind.System && ofKind.isEmpty()) {
                    item(key = "none", span = { GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(R.string.no_photos), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                items(ofKind, key = { "${it.key.kind} ${it.key.id}" }, contentType = { ItemType.Album }) { album ->
                    AlbumTile(album.name ?: stringResource(R.string.album_without_name), album.count, onClick = { onOpen(album.key, album.name) }) {
                        album.cover?.let { Cover(it, coverSize) } ?: IconCover(R.drawable.ic_photos)
                    }
                }
            }
        }
    }

    if (naming) {
        AlbumNameDialog(
            title = stringResource(R.string.new_album),
            confirm = stringResource(R.string.create),
            onConfirm = { naming = false; onCreate(it) },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun KindChips(shown: Shown, onShow: (Shown) -> Unit, modifier: Modifier) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp).selectableGroup(),
    ) {
        Shown.entries.forEach {
            FilterChip(
                selected = it == shown,
                onClick = { onShow(it) },
                label = { Text(stringResource(it.label)) },
                leadingIcon = if (it != shown) null else {
                    { Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
                },
            )
        }
    }
}

/** [count] 가 null 이면 장수를 적지 않는다. */
@Composable
private fun AlbumTile(name: String, count: Int?, onClick: () -> Unit, cover: @Composable () -> Unit) {
    Column(Modifier.clip(MaterialTheme.shapes.medium).clickable(role = Role.Button, onClick = onClick)) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(MaterialTheme.shapes.medium)) { cover() }
        Column(Modifier.padding(horizontal = 4.dp, vertical = 8.dp)) {
            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (count != null) {
                Text(
                    text = pluralStringResource(R.plurals.photo_count, count, count),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun Cover(photo: GridPhoto, size: ThumbnailSize) =
    ThumbnailImage(remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) }, Modifier.fillMaxSize())

@Composable
internal fun IconCover(@DrawableRes icon: Int) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
