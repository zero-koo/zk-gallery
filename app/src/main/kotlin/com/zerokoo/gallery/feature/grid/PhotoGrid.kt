package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toOffset
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.MonthHeader
import com.zerokoo.gallery.core.ui.SmallTextOnPhoto
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberMonthNames
import com.zerokoo.gallery.core.ui.rememberShortDateNames
import com.zerokoo.gallery.core.ui.sharedPhoto
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.abs
import kotlin.math.roundToInt

/** LazyVerticalGrid 가 목록이 바뀔 때 보던 칸을 스스로 찾는 거리. */
private const val COMPOSE_KEEPS = 200

/** 사진 사이. */
internal val PhotoGap = 2.dp

/** 다시 쓰는 칸이 머리글과 사진 사이에서 섞이지 않게 나눈다. */
internal enum class ItemType { Header, Photo }

/**
 * [barColor] 는 위쪽 막대의 색이다. 위에 붙은 머리글이 막대와 한 덩어리로 보이게 같은 색을 쓴다.
 * 벌리고 오므리면 [choices] 가운데 고른 것을 [onChooseDensity] 로 알리고, [density] 가 바뀌어 올 때까지는 그리는 크기만 바뀌어 있다.
 * [viewedId] 는 마지막에 전체 화면으로 본 사진이다. 전체 화면에서 돌아왔을 때 보이지 않으면 그 자리로 간다.
 * [expiresUtc] 에 있는 사진에는 완전히 지워질 날을 적는다. [onOpen] 이 null 이면 누를 때 열지 않고 고른다.
 * 길게 누르거나 누른 채 끌면 [onSelect] 로 고른 것 모두를 알린다. [selectedIds] 가 있는 동안은 누르면 열지 않고 고른다.
 * [onSelect] 가 null 이면 고를 수 없는 격자다.
 */
@Composable
fun PhotoGrid(
    items: GridItems,
    density: Density,
    choices: List<Density>,
    onChooseDensity: (Density) -> Unit,
    state: LazyGridState,
    barColor: Color,
    contentPadding: PaddingValues,
    favoriteIds: Set<Long>,
    viewedId: Long?,
    onOpen: ((photoId: Long) -> Unit)?,
    selectedIds: Set<Long> = emptySet(),
    expiresUtc: Map<Long, Long> = emptyMap(),
    onSelect: ((Set<Long>) -> Unit)? = null,
) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
    val width = constraints.maxWidth
    val scope = rememberCoroutineScope()
    val pinch = remember { PinchState(scope) }
    val bottom = constraints.maxHeight - with(LocalDensity.current) { contentPadding.calculateBottomPadding().roundToPx() }
    KeepPlace(state, items, density, width, bottom, pinch)
    val openPhoto = showViewedOnReturn(state, items, viewedId, onOpen ?: {})

    val latestItems by rememberUpdatedState(items)
    val drag = remember(state) { DragSelect(state, scope) { latestItems } }
    val selecting = selectedIds.isNotEmpty()
    val tap by rememberUpdatedState { id: Long ->
        if (selecting || onOpen == null) onSelect?.invoke(if (id in selectedIds) selectedIds - id else selectedIds + id) else openPhoto(id)
    }
    val longPress by rememberUpdatedState(onSelect?.let { { id: Long -> drag.start(id, selectedIds, it) } })

    val dates = rememberDateNames()
    val shortDates = rememberShortDateNames()
    val monthNames = rememberMonthNames()
    val thumbnailSize = ThumbnailSize.forCell(width / density.columns)

    val endPinch by rememberUpdatedState {
        val next = density.afterPinch(pinch.fingers, choices)
        pinch.end(if (next == density) null else state.photoAt(pinch.center))
        if (next != density) onChooseDensity(next)
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(density.columns),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(PhotoGap),
        verticalArrangement = Arrangement.spacedBy(PhotoGap),
        modifier = Modifier.fillMaxSize().pinch(pinch) { endPinch() }.dragSelect(drag),
    ) {
        items.photos.months.forEachIndexed { index, (month, photos) ->
            if (items.hasHeaders) {
                stickyHeader(key = month?.toString() ?: "unknown", contentType = ItemType.Header) {
                    val pinned by remember(items, index) {
                        derivedStateOf { items.monthOf(state.firstVisibleItemIndex) == index }
                    }
                    MonthHeader(month.name(monthNames), if (pinned) barColor else MaterialTheme.colorScheme.surface)
                }
            }
            items(photos.size, key = { photos[it].mediaStoreId }, contentType = { ItemType.Photo }) { place ->
                val photo = photos[place]
                val id = photo.mediaStoreId
                PhotoCell(
                    photo,
                    zone = items.photos.zone,
                    dates,
                    size = thumbnailSize,
                    isFavorite = id in favoriteIds,
                    isViewed = id == viewedId,
                    isSelected = if (selecting) id in selectedIds else null,
                    expires = expiresUtc[id]?.let { Instant.ofEpochMilli(it).atZone(items.photos.zone) },
                    shortDates = shortDates,
                    tapSelects = onOpen == null,
                    onClick = { tap(id) },
                    onLongClick = longPress?.let { { it(id) } },
                )
            }
        }
    }
    GridFastScroller(items, density.columns, state) { index ->
        items.photos.months[index]
            .month
            .name(monthNames)
    }
}

internal fun LazyGridState.photoAt(point: Offset): HeldPhoto? =
    layoutInfo.visibleItemsInfo
        .filter { it.contentType == ItemType.Photo }
        .minByOrNull { (IntRect(it.offset, it.size).center.toOffset() - point).getDistanceSquared() }
        ?.let { cell ->
            // 가운데가 머리글이나 틈이면 사진의 가까운 끝을 잡는다.
            val y = point.y.coerceIn(cell.offset.y.toFloat(), (cell.offset.y + cell.size.height).toFloat())
            HeldPhoto(cell.key as Long, y, (y - cell.offset.y) / cell.size.height)
        }

/**
 * 목록이 바뀌어도 화면 맨 위에 보이던 사진을 같은 높이에 둔다. 앱이 끝났다 되살아날 때도 그렇다.
 * Compose 도 같은 열쇠를 찾아 자리를 옮기지만 앞뒤 [COMPOSE_KEEPS] 칸까지만 본다. 맨 위를 보고 있었으면 새 사진이 보이게 맨 위에 둔다.
 * 벌리고 오므려 열 수가 바뀌면 두 손가락 사이에 있던 사진을 그 높이에 둔다. 접거나 펴서 칸의 크기가 바뀌면 맨 위에 보이던 곳을 맨 위에 둔다.
 */
@Composable
private fun KeepPlace(
    state: LazyGridState,
    items: GridItems,
    density: Density,
    width: Int,
    bottom: Int,
    pinch: PinchState,
) {
    val shown = rememberSaveable(state, saver = shownSaver(state)) { Shown() }
    val cell = cellSize(width, with(LocalDensity.current) { PhotoGap.toPx() }, density.columns)
    SideEffect {
        val old = shown.items
        val oldCell = shown.cell
        val oldBottom = shown.bottom
        shown.items = items
        shown.cell = cell
        shown.bottom = bottom
        val pinched = if (oldCell != cell && width > 0) pinch.relaid(oldCell / cell) else null
        // 창이 새로 붙으면 시스템 막대의 여백을 나중에 안다. 격자의 끝에서는 그때 다시 놓아야 끝에 닿는다.
        if (oldCell != cell || (oldBottom != bottom && shown.placed?.isStill(state) == true)) {
            val held = pinched ?: shown.top(state).also { shown.placed = it }
            val item = held?.takeIf { width > 0 }?.let { items.itemOf(it.id) }
            if (item != null) return@SideEffect state.putAt(item, (held.y - held.part * cell).roundToInt())
        }
        if (old != null && old !== items) state.follow(old, items)
    }
}

/** [item] 의 위가 격자의 위에서 [y] 만큼 내려온 곳에 오게 한다. */
private fun LazyGridState.putAt(
    item: Int,
    y: Int,
) = requestScrollToItem(item, -y)

private fun LazyGridState.follow(
    old: GridItems,
    new: GridItems,
) {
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
private fun showViewedOnReturn(
    state: LazyGridState,
    items: GridItems,
    viewedId: Long?,
    onOpen: (Long) -> Unit,
): (Long) -> Unit {
    var left by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state) {
        if (!left) return@LaunchedEffect
        left = false
        val item = viewedId?.let(items::itemOf) ?: return@LaunchedEffect
        val layout = snapshotFlow { state.layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
        val header =
            layout.visibleItemsInfo
                .firstOrNull { it.contentType == ItemType.Header }
                ?.size
                ?.height ?: 0
        val isSeen =
            layout.visibleItemsInfo.any {
                it.index == item && it.offset.y >= header && it.offset.y + it.size.height <= layout.viewportEndOffset
            }
        if (!isSeen) state.scrollToItem(item, -(layout.viewportSize.height / 3))
    }
    return { id ->
        left = true
        onOpen(id)
    }
}

/** 화면에 놓인 것. [placed] 는 칸의 크기가 바뀌었을 때 화면 맨 위에 두려 한 사진이다. */
private class Shown(
    var placed: HeldPhoto? = null,
) {
    var items: GridItems? = null
    var cell = 0f
    var bottom = 0

    /**
     * 지금 맨 위에 보이는 사진. 맨 위를 보고 있으면 null 이다.
     * [placed] 를 둔 뒤로 넘기지 않았으면 그대로 준다. 줄의 첫 사진으로 바꾸면 접고 펼 때마다 조금씩 앞으로 간다.
     */
    fun top(state: LazyGridState): HeldPhoto? {
        val layout = state.layoutInfo
        val seen = layout.visibleItemsInfo
        // 메뉴가 옮겨 가는 동안 너비가 없을 때가 있다. 그때 보이는 것은 보던 것이 아니다.
        return if (seen.isEmpty() || layout.viewportSize.width == 0 || placed?.isStill(state) == true) {
            placed
        } else if (state.isAtTop) {
            null
        } else {
            topSeen(seen)
        }
    }
}

/** 두려 한 곳에 있는지. 아래에 남은 사진이 모자라면 격자가 그보다 아래에 둔다. */
private fun HeldPhoto.isStill(state: LazyGridState): Boolean {
    val item = state.layoutInfo.visibleItemsInfo.find { it.key == id } ?: return false
    val below = item.offset.y + part * item.size.height - y
    return abs(below) <= 1f || (below > 0 && !state.canScrollForward)
}

/** 맨 위에 붙은 달 머리글에 다 가리지 않은 첫 사진. */
private fun topSeen(items: List<LazyGridItemInfo>): HeldPhoto? {
    val header = items.firstOrNull { it.contentType == ItemType.Header && it.offset.y <= 0 }?.size?.height ?: 0
    val photo = items.firstOrNull { it.contentType == ItemType.Photo && it.offset.y + it.size.height > header } ?: return null
    val y =
        photo.offset.y
            .coerceAtLeast(header)
            .toFloat()
    return HeldPhoto(photo.key as Long, y, (y - photo.offset.y) / photo.size.height)
}

private fun shownSaver(state: LazyGridState) =
    Saver<Shown, ArrayList<Any>>(
        save = { shown -> shown.top(state)?.let { arrayListOf(it.id, it.y, it.part) } },
        restore = { (id, y, part) -> Shown(HeldPhoto(id as Long, y as Float, part as Float)) },
    )

private val LazyGridState.isAtTop get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private val LazyGridState.topPhoto get() = layoutInfo.visibleItemsInfo.firstOrNull { it.contentType == ItemType.Photo }

@Composable
private fun YearMonth?.name(names: DateTimeFormatter): String = this?.format(names) ?: stringResource(R.string.date_unknown)

@Composable
private fun SelectionMark(
    isSelected: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(24.dp)
                .background(if (isSelected) colors.primary else colors.scrim.copy(alpha = 0.3f), CircleShape)
                .border(2.dp, if (isSelected) colors.onPrimary else Color.White, CircleShape),
    ) {
        if (isSelected) Icon(painterResource(R.drawable.ic_check), null, tint = colors.onPrimary, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun PhotoCell(
    photo: GridPhoto,
    zone: ZoneId,
    dates: DateTimeFormatter,
    size: ThumbnailSize,
    isFavorite: Boolean,
    isViewed: Boolean,
    isSelected: Boolean?,
    expires: ZonedDateTime?,
    shortDates: DateTimeFormatter,
    tapSelects: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
) {
    val resources = LocalResources.current
    Box(
        Modifier
            .aspectRatio(1f)
            .then(if (isViewed) Modifier.sharedPhoto(photo.mediaStoreId) else Modifier)
            .combinedClickable(
                onClickLabel =
                    if (isSelected != null ||
                        tapSelects
                    ) {
                        stringResource(if (isSelected == true) R.string.deselect else R.string.select)
                    } else {
                        null
                    },
                onLongClickLabel = onLongClick?.let { stringResource(R.string.select) },
                onClick = onClick,
                onLongClick = onLongClick,
            ).semantics {
                if (isSelected != null) selected = isSelected
                val description = resources.photoDescription(photo.dateTakenUtc, zone, dates)
                contentDescription =
                    when {
                        expires != null -> resources.getString(R.string.photo_expires, description, expires.format(dates))
                        isFavorite -> resources.getString(R.string.photo_favorite, description)
                        else -> description
                    }
            },
    ) {
        ThumbnailImage(
            thumbnail = remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) },
            // 줄어든 둘레로 고른 사진을 색 없이도 알아본다.
            modifier = Modifier.fillMaxSize().padding(if (isSelected == true) 8.dp else 0.dp),
        )
        if (isSelected != null) SelectionMark(isSelected, Modifier.align(Alignment.TopStart).padding(4.dp))
        if (expires != null) {
            SmallTextOnPhoto(expires.format(shortDates), Modifier.align(Alignment.BottomStart).clearAndSetSemantics {})
        }
        if (isFavorite) {
            Icon(
                painter = painterResource(R.drawable.ic_favorites_selected),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiaryFixedDim,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f), CircleShape)
                        .padding(4.dp)
                        .size(16.dp),
            )
        }
    }
}
