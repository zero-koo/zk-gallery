package com.zerokoo.gallery.feature.albums

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.AlbumNameDialog
import com.zerokoo.gallery.core.ui.ChoiceChips
import com.zerokoo.gallery.core.ui.GlassButton
import com.zerokoo.gallery.core.ui.Guide
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.localNumber
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.STRIP_PHOTOS
import com.zerokoo.gallery.data.model.contentUri

private val StripShape = RoundedCornerShape(30.dp)

/** 사진 한 장의 너비를 높이로 나눈 것. */
private const val PHOTO_RATIO = 0.86f

/** 목록에 둘 묶음. [kinds] 의 차례대로 놓인다. */
private enum class Shown(
    @param:StringRes val label: Int,
    val kinds: List<AlbumKind>,
) {
    All(R.string.albums_all, listOf(AlbumKind.Manual, AlbumKind.System)),
    Manual(R.string.albums_manual, listOf(AlbumKind.Manual)),
    System(R.string.albums_system, listOf(AlbumKind.System)),
}

/** [onOpen] 은 연 앨범과 그 이름을 받는다. 새로 만든 앨범도 바로 연다. */
@Composable
fun AlbumsScreen(
    onOpen: (AlbumKey, name: String?) -> Unit,
    viewModel: AlbumsViewModel = hiltViewModel(),
) {
    val albums by viewModel.albums.collectAsStateWithLifecycle()
    AlbumsContent(
        albums = albums,
        onOpen = onOpen,
        onCreate = { name -> viewModel.create(name) { id -> onOpen(AlbumKey(AlbumKind.Manual, id), name) } },
    )
}

/** [albums] 가 null 이면 아직 읽는 중이다. */
@Composable
fun AlbumsContent(
    albums: List<Album>?,
    onOpen: (AlbumKey, name: String?) -> Unit,
    onCreate: (name: String) -> Unit,
) {
    var naming by rememberSaveable { mutableStateOf(false) }

    Box {
        AlbumList(albums, onOpen)
        // 위쪽 막대 안에 두면 그림자가 막대의 끝에서 잘린다.
        GlassButton(
            R.drawable.ic_add,
            stringResource(R.string.new_album),
            onClick = { naming = true },
            Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 6.dp, end = 12.dp),
        )
    }

    if (naming) {
        AlbumNameDialog(
            title = stringResource(R.string.new_album),
            confirm = stringResource(R.string.create),
            onConfirm = { name ->
                naming = false
                onCreate(name)
            },
            onDismiss = { naming = false },
        )
    }
}

@Composable
private fun AlbumList(
    albums: List<Album>?,
    onOpen: (AlbumKey, name: String?) -> Unit,
) {
    val grid = rememberLazyGridState()
    val scrolled by remember { derivedStateOf { grid.canScrollBackward } }
    var shown by rememberSaveable { mutableStateOf(Shown.All) }
    TitledScreen(stringResource(R.string.albums), scrolled) { barColor, listPadding ->
        if (albums == null) return@TitledScreen
        ChoiceChips(Shown.entries, shown, onChoose = { shown = it }, Modifier.background(barColor)) { stringResource(it.label) }
        val listed = shown.kinds.flatMap { kind -> albums.filter { it.key.kind == kind } }
        if (listed.isEmpty()) {
            return@TitledScreen Guide(
                stringResource(if (shown == Shown.System) R.string.no_photos else R.string.no_albums),
            )
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(if (currentScreenWidth() == ScreenWidth.Narrow) 1 else 2),
            state = grid,
            contentPadding = PaddingValues(start = 14.dp, top = 8.dp, end = 14.dp, bottom = listPadding.calculateBottomPadding()),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(listed, key = { "${it.key.kind} ${it.key.id}" }) { album -> AlbumStrip(album) { onOpen(album.key, album.name) } }
        }
    }
}

/** 사진을 이은 띠와 그 위의 이름표. 사진이 [STRIP_PHOTOS] 장보다 적으면 남은 자리는 비워 둔다. */
@Composable
private fun AlbumStrip(
    album: Album,
    onClick: () -> Unit,
) {
    val backdrop = rememberBackdrop()
    Box(Modifier.clip(StripShape).clickable(role = Role.Button, onClick = onClick)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(PHOTO_RATIO * STRIP_PHOTOS)
                    .backdropSource(backdrop)
                    .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            val size = ThumbnailSize.forCell(with(LocalDensity.current) { 140.dp.roundToPx() })
            if (album.strip.isEmpty()) {
                IconCover(R.drawable.ic_photos)
            } else {
                repeat(STRIP_PHOTOS) { index ->
                    Box(Modifier.weight(1f).fillMaxHeight()) { album.strip.getOrNull(index)?.let { Cover(it, size) } }
                }
            }
        }
        val count = pluralStringResource(R.plurals.photo_count, album.count, album.count)
        Glass(backdrop, NameHeight / 2, Modifier.align(Alignment.BottomStart).padding(10.dp).heightIn(min = NameHeight)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 17.dp, vertical = 6.dp),
            ) {
                Text(
                    text = album.name ?: stringResource(R.string.album_without_name),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text(
                    text = localNumber(album.count),
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    modifier = Modifier.semantics { contentDescription = count },
                )
            }
        }
    }
}

private val NameHeight = 42.dp

@Composable
internal fun Cover(
    photo: GridPhoto,
    size: ThumbnailSize,
) = ThumbnailImage(remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) }, Modifier.fillMaxSize())

@Composable
internal fun IconCover(
    @DrawableRes icon: Int,
) {
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
