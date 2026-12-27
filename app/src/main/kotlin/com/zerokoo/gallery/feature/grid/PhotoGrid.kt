package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.DateShape
import com.zerokoo.gallery.core.ui.LocalIsCovered
import com.zerokoo.gallery.core.ui.SmallTextOnPhoto
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.glass.Backdrop
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.photoDescription
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.sharedPhoto
import com.zerokoo.gallery.core.ui.titled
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

/** 돌아온 격자에서 보던 사진을 화면의 몇 분의 1 아래에 둘지. */
private const val VIEWED_FROM_TOP = 3

/** 사진 사이. */
internal val PhotoGap = 2.dp

/** 날과 날 사이. */
private val DayGap = 12.dp

/** 사진과 화면 끝 사이. */
private val SideGap = 12.dp

/** 날과 날 사이에 놓는 칸. 그 위아래에도 사진 사이가 하나씩 있다. */
private val DayGapItem = DayGap - PhotoGap * 2

/** 하루의 사진이 이룬 덩어리의 모서리. */
private val DayCorner = 24.dp

/** 다시 쓰는 칸이 틈과 사진 사이에서 섞이지 않게 나눈다. */
internal enum class ItemType { Photo, Gap }

/**
 * 날마다 한 덩어리로 이은 사진과, 그 왼쪽의 날짜. [showsDates] 가 false 면 하루의 사진처럼 제목이 이미 날짜라 날짜를 세우지 않는다.
 * [contentPadding] 의 위는 제목이 가리는 높이다. 사진은 그 뒤로 옅어지며 지나간다. 그려진 것은 [backdrop] 에 담겨 제목 옆의 유리에도 비친다.
 * 벌리고 오므리면 [choices] 가운데 고른 것을 [onChooseDensity] 로 알리고, [density] 가 바뀌어 올 때까지는 그리는 크기만 바뀌어 있다.
 * [viewedId] 는 마지막에 전체 화면으로 본 사진이다. 전체 화면에서 돌아왔을 때 보이지 않으면 그 자리로 간다.
 * [expiresUtc] 에 있는 사진에는 완전히 지워질 날을 적는다. [onOpen] 이 null 이면 누를 때 열지 않고 고른다.
 * 길게 누르거나 누른 채 끌면 고른 것 모두를 알린다. [selection] 이 고르는 중이면 눌러도 열지 않고 고른다.
 */
@Composable
fun PhotoGrid(
    items: GridItems,
    density: Density,
    choices: List<Density>,
    onChooseDensity: (Density) -> Unit,
    state: LazyGridState,
    backdrop: Backdrop,
    contentPadding: PaddingValues,
    favoriteIds: Set<Long>,
    viewedId: Long?,
    onOpen: ((photoId: Long) -> Unit)?,
    showsDates: Boolean = true,
    expiresUtc: Map<Long, Long> = emptyMap(),
    selection: GridSelection = GridSelection.None,
) = BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
    val direction = LocalLayoutDirection.current
    val insetStart = contentPadding.calculateStartPadding(direction)
    val insetEnd = contentPadding.calculateEndPadding(direction)
    val insetTop = contentPadding.calculateTopPadding()
    val start = insetStart + if (showsDates) RailWidth else SideGap
    val end = insetEnd + SideGap
    val columns = density.columns
    val measure =
        with(LocalDensity.current) {
            GridMeasure(
                viewport = constraints.maxHeight - insetTop.roundToPx() - contentPadding.calculateBottomPadding().roundToPx(),
                width = (constraints.maxWidth - start.roundToPx() - end.roundToPx()).coerceAtLeast(0),
                gap = PhotoGap.roundToPx(),
                dayGap = DayGapItem.roundToPx() + PhotoGap.roundToPx() * 2,
            )
        }
    // 놓인 칸의 자리는 여백 안에서 센 것이고 손가락의 자리는 여백까지 센 것이다.
    val origin = with(LocalDensity.current) { Offset((if (direction == LayoutDirection.Ltr) start else end).toPx(), insetTop.toPx()) }
    val latestOrigin by rememberUpdatedState(origin)

    val scope = rememberCoroutineScope()
    val pinch = remember { PinchState(scope) }
    KeepPlace(state, items, density, measure, pinch)
    val openPhoto = showViewedOnReturn(state, items, viewedId, onOpen ?: {})

    val latestItems by rememberUpdatedState(items)
    val drag = remember(state) { DragSelect(state, scope) { latestItems } }
    val selectedIds = selection.ids
    val onSelect = selection.onSelect
    val selecting = selection.isActive
    val tap by rememberUpdatedState { id: Long ->
        if (selecting || onOpen == null) onSelect?.invoke(if (id in selectedIds) selectedIds - id else selectedIds + id) else openPhoto(id)
    }
    val longPress by rememberUpdatedState(onSelect?.let { { id: Long -> drag.start(id, selectedIds, it) } })

    val dates = rememberDateNames()
    val shortDates = rememberDateNames(DateShape.ShortDate)
    val thumbnailSize = ThumbnailSize.forCell(measure.width / columns)

    val markSize = with(LocalDensity.current) { MarkSize.forCell((measure.width / columns).toDp()) }
    val endPinch by rememberUpdatedState {
        val next = density.afterPinch(pinch.fingers, choices)
        pinch.end(if (next == density) null else state.photoAt(pinch.center - origin))
        if (next != density) onChooseDensity(next)
    }

    Box(Modifier.fillMaxSize().backdropSource(backdrop).background(MaterialTheme.colorScheme.surface)) {
        Box(Modifier.fillMaxSize().pinch(pinch) { endPinch() }.dragSelect(drag) { latestOrigin }) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                state = state,
                contentPadding = PaddingValues(start, insetTop, end, contentPadding.calculateBottomPadding()),
                horizontalArrangement = Arrangement.spacedBy(PhotoGap),
                verticalArrangement = Arrangement.spacedBy(PhotoGap),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(
                    count = items.size,
                    // 틈의 열쇠는 Int 라 사진의 번호와 겹치지 않는다.
                    key = { items.photoAt(it)?.mediaStoreId ?: items.dateOf(it)?.toEpochDay()?.toInt() ?: Int.MIN_VALUE },
                    span = { GridItemSpan(if (items.isGap(it)) maxLineSpan else 1) },
                    contentType = { if (items.isGap(it)) ItemType.Gap else ItemType.Photo },
                ) { item ->
                    val day = items.dayOf(item)
                    val photos = items.photosOf(day)
                    val inDay = item - items.startOf(day)
                    val photo = photos.getOrNull(inDay) ?: return@items Spacer(Modifier.height(DayGapItem))
                    val id = photo.mediaStoreId
                    PhotoCell(
                        photo,
                        zone = items.photos.zone,
                        dates,
                        size = thumbnailSize,
                        markSize = markSize,
                        shape = dayCorners(inDay, photos.size, columns),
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
            if (showsDates) {
                val cell = cellSize(measure.width, measure.gap.toFloat(), columns)
                DateRail(items, state, cell, insetStart, insetTop, modifier = Modifier.matchParentSize())
            }
        }
        TopFade(state, insetTop, Modifier.matchParentSize())
    }
    Box(Modifier.matchParentSize().padding(start = insetStart, top = insetTop, end = insetEnd)) {
        GridFastScroller(items, columns, measure, state, backdrop, showsMonth = showsDates)
    }
}

/** 하루의 덩어리에서 바깥 모서리에 놓인 칸만 둥글다. 마지막 줄이 다 차지 않으면 그 끝은 각지다. 둥근 데가 없으면 null. */
internal fun dayCorners(
    index: Int,
    count: Int,
    columns: Int,
): Shape? {
    fun corner(isOuter: Boolean) = if (isOuter) DayCorner else 0.dp
    val topStart = index == 0
    val topEnd = index == columns - 1
    val bottomStart = index == (count - 1) / columns * columns
    val bottomEnd = index == count - 1 && count % columns == 0
    val isTop = topStart || topEnd
    val isBottom = bottomStart || bottomEnd
    return if (isTop || isBottom) {
        RoundedCornerShape(corner(topStart), corner(topEnd), corner(bottomEnd), corner(bottomStart))
    } else {
        null
    }
}

/**
 * 사진이 제목 뒤로 옅어지며 지나가게 한다. [title] 은 시스템 막대까지 더한 제목의 높이다.
 * 맨 위에 있을 때는 첫 줄까지 옅어지지 않게 넘긴 만큼만 나타난다.
 */
@Composable
private fun TopFade(
    state: LazyGridState,
    title: Dp,
    modifier: Modifier = Modifier,
) {
    val surface = MaterialTheme.colorScheme.surface
    Spacer(
        modifier.drawWithCache {
            val end = (title + FadeBelowTitle).toPx()
            val brush =
                Brush.verticalGradient(
                    ((title - FadeInTitle).toPx() / end).coerceAtLeast(0f) to surface,
                    ((title - FadeUnderText).toPx() / end).coerceAtLeast(0f) to surface.copy(alpha = 0.7f),
                    1f to surface.copy(alpha = 0f),
                    endY = end,
                )
            onDrawBehind {
                val scrolled = if (state.firstVisibleItemIndex > 0) 1f else state.firstVisibleItemScrollOffset / FadeBelowTitle.toPx()
                drawRect(brush, size = Size(size.width, end), alpha = scrolled.coerceAtMost(1f))
            }
        },
    )
}

/** 제목의 아래 끝에서 옅어지기 시작하는 곳, 글이 끝나는 곳, 다 옅어지는 곳까지. */
private val FadeInTitle = 44.dp
private val FadeUnderText = 11.dp
private val FadeBelowTitle = 20.dp

/** [point] 는 격자의 여백 안에서 센 자리다. 줄부터 고른다. 덜 찬 줄의 빈 끝에서는 위 줄의 사진이 아니라 그 줄의 마지막 사진이다. */
internal fun LazyGridState.photoAt(point: Offset): HeldPhoto? =
    layoutInfo.visibleItemsInfo
        .filter { it.contentType == ItemType.Photo }
        .minWithOrNull(
            compareBy(
                { maxOf(it.offset.y - point.y, point.y - it.offset.y - it.size.height, 0f) },
                { abs(it.offset.x + it.size.width / 2f - point.x) },
            ),
        )?.let { cell ->
            // 가운데가 틈이면 사진의 가까운 끝을 잡는다.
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
    measure: GridMeasure,
    pinch: PinchState,
) {
    val shown = rememberSaveable(state, saver = shownSaver(state)) { Shown() }
    val width = measure.width
    val cell = cellSize(width, measure.gap.toFloat(), density.columns)
    SideEffect {
        val old = shown.items
        val oldCell = shown.cell
        val oldViewport = shown.viewport
        shown.items = items
        shown.cell = cell
        shown.viewport = measure.viewport
        val pinched = if (oldCell != cell && width > 0) pinch.relaid(oldCell / cell) else null
        // 창이 새로 붙으면 시스템 막대의 여백을 나중에 안다. 격자의 끝에서는 그때 다시 놓아야 끝에 닿는다.
        if (oldCell != cell || (oldViewport != measure.viewport && shown.placed?.isStill(state) == true)) {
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
    val isCovered = LocalIsCovered.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // 본 사진의 번호가 덮임이 풀린 뒤에 올 때가 있다.
    LaunchedEffect(state, isCovered, viewedId) {
        if (!left || isCovered) return@LaunchedEffect
        viewedId?.let(items::itemOf)?.let { state.show(it) }
        // 뒤로 가기를 미리 보는 동안에는 아직 돌아온 것이 아니다. 그만두면 다시 덮인다.
        lifecycle.currentStateFlow.first { it == Lifecycle.State.RESUMED }
        left = false
    }
    return { id ->
        left = true
        onOpen(id)
    }
}

private suspend fun LazyGridState.show(item: Int) {
    val layout = snapshotFlow { layoutInfo }.first { it.visibleItemsInfo.isNotEmpty() }
    val isSeen =
        layout.visibleItemsInfo.any {
            it.index == item && it.offset.y >= 0 && it.offset.y + it.size.height <= layout.viewportEndOffset
        }
    if (!isSeen) scrollToItem(item, -(layout.viewportSize.height / VIEWED_FROM_TOP))
}

/** 화면에 놓인 것. [placed] 는 칸의 크기가 바뀌었을 때 화면 맨 위에 두려 한 사진이다. */
private class Shown(
    var placed: HeldPhoto? = null,
) {
    var items: GridItems? = null
    var cell = 0f
    var viewport = 0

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

private fun topSeen(items: List<LazyGridItemInfo>): HeldPhoto? {
    val photo = items.firstTopPhoto() ?: return null
    val y =
        photo.offset.y
            .coerceAtLeast(0)
            .toFloat()
    return HeldPhoto(photo.key as Long, y, (y - photo.offset.y) / photo.size.height)
}

/** 제목 아래에 조금이라도 보이는 첫 사진. */
private fun List<LazyGridItemInfo>.firstTopPhoto() = firstOrNull { it.contentType == ItemType.Photo && it.offset.y + it.size.height > 0 }

private fun shownSaver(state: LazyGridState) =
    Saver<Shown, ArrayList<Any>>(
        save = { shown -> shown.top(state)?.let { arrayListOf(it.id, it.y, it.part) } },
        restore = { (id, y, part) -> Shown(HeldPhoto(id as Long, y as Float, part as Float)) },
    )

private val LazyGridState.isAtTop get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private val LazyGridState.topPhoto get() = layoutInfo.visibleItemsInfo.firstTopPhoto()

@Composable
internal fun YearMonth?.name(names: DateTimeFormatter): String = this?.titled(names) ?: stringResource(R.string.date_unknown)

/** 고르는 동안 칸에 두는 표시와, 고른 사진을 줄이는 둘레의 크기. */
private enum class MarkSize(
    val mark: Dp,
    val check: Dp,
    val margin: Dp,
    val frame: Dp,
    val corner: Dp,
) {
    Regular(mark = 26.dp, check = 18.dp, margin = 7.dp, frame = 8.dp, corner = 16.dp),

    /** 좁은 창의 작은 칸에서 고른 사진이 표시에 다 가려지지 않게 한다. */
    Small(mark = 18.dp, check = 14.dp, margin = 3.dp, frame = 4.dp, corner = 10.dp),
    ;

    companion object {
        fun forCell(side: Dp) = if (side < 52.dp) Small else Regular
    }
}

@Composable
private fun SelectionMark(
    isSelected: Boolean,
    size: MarkSize,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .size(size.mark)
                .then(
                    if (isSelected) {
                        Modifier.background(colors.primary, CircleShape)
                    } else {
                        Modifier.background(colors.scrim.copy(alpha = 0.3f), CircleShape).border(2.dp, Color.White, CircleShape)
                    },
                ),
    ) {
        if (isSelected) Icon(painterResource(R.drawable.ic_check), null, tint = colors.onPrimary, modifier = Modifier.size(size.check))
    }
}

@Composable
private fun PhotoCell(
    photo: GridPhoto,
    zone: ZoneId,
    dates: DateTimeFormatter,
    size: ThumbnailSize,
    markSize: MarkSize,
    shape: Shape?,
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
            .then(if (shape != null) Modifier.clip(shape) else Modifier)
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
                testTag = "photo-${photo.mediaStoreId}"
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
        // 줄어든 둘레로 고른 사진을 색 없이도 알아본다.
        Box(if (isSelected == true) Modifier.selectedFrame(markSize) else Modifier) {
            ThumbnailImage(
                thumbnail = remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) },
                modifier = Modifier.fillMaxSize(),
            )
            if (isFavorite) Star(Modifier.align(Alignment.BottomStart))
        }
        if (isSelected != null) SelectionMark(isSelected, markSize, Modifier.align(Alignment.TopEnd).padding(markSize.margin))
        if (expires != null) {
            SmallTextOnPhoto(
                expires.format(shortDates),
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(6.dp)
                    .clip(CircleShape)
                    .clearAndSetSemantics {},
            )
        }
    }
}

@Composable
private fun Modifier.selectedFrame(size: MarkSize): Modifier =
    background(MaterialTheme.colorScheme.run { primary.copy(alpha = 0.22f).compositeOver(surface) })
        .padding(size.frame)
        .clip(RoundedCornerShape(size.corner))

/** 사진의 밝기를 알 수 없으므로 별의 둘레만 어둡게 하고 밖으로 갈수록 옅어진다. */
@Composable
private fun Star(modifier: Modifier = Modifier) {
    val scrim = MaterialTheme.colorScheme.scrim
    Icon(
        painter = painterResource(R.drawable.ic_favorites_selected),
        contentDescription = null,
        tint = Color.White,
        modifier =
            modifier
                .drawBehind { drawRect(Brush.radialGradient(0.4f to scrim.copy(alpha = 0.6f), 1f to scrim.copy(alpha = 0f))) }
                .padding(8.dp)
                .size(18.dp),
    )
}
