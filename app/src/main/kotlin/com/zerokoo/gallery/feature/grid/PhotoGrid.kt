package com.zerokoo.gallery.feature.grid

import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import coil3.SingletonImageLoader
import coil3.compose.AsyncImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.image.thumbnailRequest
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.sharedPhoto
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.first
import kotlin.math.abs
import kotlin.math.roundToInt
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** LazyVerticalGrid 가 목록이 바뀔 때 보던 칸을 스스로 찾는 거리. */
private const val COMPOSE_KEEPS = 200

/** 사진 사이. */
internal val PhotoGap = 2.dp

/** 다시 쓰는 칸이 머리글과 사진 사이에서 섞이지 않게 나눈다. */
internal enum class ItemType { Header, Photo }

/**
 * [barColor] 는 위쪽 막대의 색이다. 위에 붙은 머리글이 막대와 한 덩어리로 보이게 같은 색을 쓴다.
 * 벌리고 오므리면 [onChooseDensity] 로 알리고, [density] 가 바뀌어 올 때까지는 그리는 크기만 바뀌어 있다.
 * [viewedId] 는 마지막에 전체 화면으로 본 사진이다. 전체 화면에서 돌아왔을 때 보이지 않으면 그 자리로 간다.
 */
@Composable
fun PhotoGrid(
    items: GridItems,
    density: Density,
    onChooseDensity: (Density) -> Unit,
    state: LazyGridState,
    barColor: Color,
    contentPadding: PaddingValues,
    favoriteIds: Set<Long>,
    viewedId: Long?,
    onOpen: (photoId: Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val pinch = remember { PinchState(scope) }
    KeepPlace(state, items, density, pinch)
    val openPhoto = showViewedOnReturn(state, items, viewedId, onOpen)

    val locale = LocalConfiguration.current.locales[0]
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    val monthNames = remember(locale) { monthFormatter(locale) }
    val thumbnailSize = ThumbnailSize.forCell(LocalWindowInfo.current.containerSize.width / density.columns)

    val endPinch by rememberUpdatedState {
        val next = density.afterPinch(pinch.fingers)
        pinch.end(if (next == density) null else state.photoAt(pinch.center))
        if (next != density) onChooseDensity(next)
    }

    Box(Modifier.fillMaxSize().clipToBounds()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(density.columns),
            state = state,
            contentPadding = contentPadding,
            horizontalArrangement = Arrangement.spacedBy(PhotoGap),
            verticalArrangement = Arrangement.spacedBy(PhotoGap),
            modifier = Modifier.fillMaxSize().pinch(pinch) { endPinch() },
        ) {
            items.photos.months.forEachIndexed { index, (month, photos) ->
                stickyHeader(key = month?.toString() ?: "unknown", contentType = ItemType.Header) {
                    val pinned by remember(items, index) {
                        derivedStateOf { items.monthOf(state.firstVisibleItemIndex) == index }
                    }
                    MonthHeader(month, monthNames, if (pinned) barColor else MaterialTheme.colorScheme.surface)
                }
                items(photos.size, key = { photos[it].mediaStoreId }, contentType = { ItemType.Photo }) {
                    val photo = photos[it]
                    val id = photo.mediaStoreId
                    PhotoCell(photo, items.photos.zone, dates, thumbnailSize, id in favoriteIds, isViewed = id == viewedId) { openPhoto(id) }
                }
            }
        }
        FastScroller(items, density.columns, state) { items.photos.months[it].month.name(monthNames) }
    }
}

private fun LazyGridState.photoAt(point: Offset): HeldPhoto? =
    layoutInfo.visibleItemsInfo.filter { it.contentType == ItemType.Photo }
        .minByOrNull { (IntRect(it.offset, it.size).center.toOffset() - point).getDistanceSquared() }
        ?.let {
            // 가운데가 머리글이나 틈이면 사진의 가까운 끝을 잡는다.
            val y = point.y.coerceIn(it.offset.y.toFloat(), (it.offset.y + it.size.height).toFloat())
            HeldPhoto(it.key as Long, y, (y - it.offset.y) / it.size.height)
        }

/**
 * 목록이 바뀌어도 화면 맨 위에 보이던 사진을 같은 높이에 둔다. 앱이 끝났다 되살아날 때도 그렇다.
 * Compose 도 같은 열쇠를 찾아 자리를 옮기지만 앞뒤 [COMPOSE_KEEPS] 칸까지만 본다. 맨 위를 보고 있었으면 새 사진이 보이게 맨 위에 둔다.
 * 열 수가 바뀌면 두 손가락 사이에 있던 사진을 그 높이에 둔다.
 */
@Composable
private fun KeepPlace(state: LazyGridState, items: GridItems, density: Density, pinch: PinchState) {
    val shown = rememberSaveable(state, saver = shownSaver(state)) { Shown() }
    val gap = with(LocalDensity.current) { PhotoGap.toPx() }
    SideEffect {
        val old = shown.items
        val oldDensity = shown.density
        shown.items = items
        shown.density = density
        val held = if (oldDensity == null || oldDensity == density) null else {
            val width = state.layoutInfo.viewportSize.width
            val cell = cellSize(width, gap, density.columns)
            pinch.relaid(cellRatio = cellSize(width, gap, oldDensity.columns) / cell)
                ?.let { photo -> items.itemOf(photo.id)?.let { it to photo.y - photo.part * cell } }
        }
        when {
            held != null -> state.putAt(held.first, held.second.roundToInt())
            old == null -> shown.restored?.let { (photoId, y) -> items.itemOf(photoId)?.let { state.putAt(it, y) } }
            old !== items -> state.follow(old, items)
        }
    }
}

/** [item] 의 위가 격자의 위에서 [y] 만큼 내려온 곳에 오게 한다. */
private fun LazyGridState.putAt(item: Int, y: Int) = requestScrollToItem(item, -y)

private fun LazyGridState.follow(old: GridItems, new: GridItems) {
    if (isAtTop) return requestScrollToItem(0)
    val top = topPhoto
    val from = top?.index ?: firstVisibleItemIndex
    val place = new.placeOf(old, from) ?: return
    // 옮기라고 하면 넘기던 것이 멈춘다.
    if (isScrollInProgress && abs(place - from) < COMPOSE_KEEPS) return
    putAt(place, top?.offset?.y ?: -firstVisibleItemScrollOffset)
}

/**
 * 전체 화면에서 멀리 넘긴 뒤 돌아오면 그 사진이 보이게 한다. 다른 자리에 갔다 오거나 화면을 돌린 때는 보던 자리를 건드리지 않는다.
 * 준 것으로 사진을 열어야 전체 화면에서 돌아온 것을 안다.
 */
@Composable
private fun showViewedOnReturn(state: LazyGridState, items: GridItems, viewedId: Long?, onOpen: (Long) -> Unit): (Long) -> Unit {
    var left by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (!left) return@LaunchedEffect
        left = false
        val item = viewedId?.let(items::itemOf) ?: return@LaunchedEffect
        val layout = snapshotFlow { state.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
        val header = layout.visibleItemsInfo.firstOrNull { it.contentType == ItemType.Header }?.size?.height ?: 0
        val isSeen = layout.visibleItemsInfo.any {
            it.index == item && it.offset.y >= header && it.offset.y + it.size.height <= layout.viewportEndOffset
        }
        if (!isSeen) state.scrollToItem(item, -(layout.viewportSize.height / 3))
    }
    return { id ->
        left = true
        onOpen(id)
    }
}

/** 화면에 놓인 것. [restored] 는 되살아나기 전에 맨 위에 보이던 사진의 id 와 높이다. */
private class Shown(val restored: Pair<Long, Int>? = null) {
    var items: GridItems? = null
    var density: Density? = null
}

private fun shownSaver(state: LazyGridState) = Saver<Shown, LongArray>(
    save = { state.topPhoto?.takeUnless { state.isAtTop }?.let { longArrayOf(it.key as Long, it.offset.y.toLong()) } },
    restore = { (photoId, y) -> Shown(photoId to y.toInt()) },
)

private val LazyGridState.isAtTop get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private val LazyGridState.topPhoto get() = layoutInfo.visibleItemsInfo.firstOrNull { it.contentType == ItemType.Photo }

@Composable
private fun YearMonth?.name(names: DateTimeFormatter): String = this?.format(names) ?: stringResource(R.string.date_unknown)

@Composable
private fun MonthHeader(month: YearMonth?, names: DateTimeFormatter, background: Color) {
    Text(
        text = month.name(names),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier
            .fillMaxWidth()
            .background(background)
            // 사진마다 날짜를 읽으므로 머리글에는 멈추지 않는다.
            .semantics { hideFromAccessibility() }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    )
}

@Composable
private fun PhotoCell(
    photo: GridPhoto,
    zone: ZoneId,
    dates: DateTimeFormatter,
    size: ThumbnailSize,
    isFavorite: Boolean,
    isViewed: Boolean,
    onClick: () -> Unit,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val loader = SingletonImageLoader.get(context)
    val thumbnail = remember(photo, size) {
        Thumbnail(photo.contentUri, photo.dateModifiedUtc, size)
    }
    var broken by remember(thumbnail) { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .then(if (isViewed) Modifier.sharedPhoto(photo.mediaStoreId) else Modifier)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable(onClick = onClick)
            .semantics {
                val description = resources.photoDescription(photo.dateTakenUtc, zone, dates)
                contentDescription = if (isFavorite) resources.getString(R.string.photo_favorite, description) else description
            },
    ) {
        AsyncImage(
            imageLoader = loader,
            model = remember(thumbnail) { thumbnailRequest(context, loader, thumbnail) },
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { broken = true },
            modifier = Modifier.fillMaxSize(),
        )
        if (broken) {
            Icon(painterResource(R.drawable.ic_broken_image), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (isFavorite) {
            Icon(
                painter = painterResource(R.drawable.ic_favorites_selected),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiaryFixedDim,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f), CircleShape)
                    .padding(4.dp)
                    .size(16.dp),
            )
        }
    }
}

private fun monthFormatter(locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale)
