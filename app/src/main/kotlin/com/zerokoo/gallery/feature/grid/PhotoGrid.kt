package com.zerokoo.gallery.feature.grid

import android.content.ContentUris
import android.provider.MediaStore
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.data.model.GridPhoto
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import kotlin.math.abs

private const val COLUMNS = 3

/** LazyVerticalGrid 가 목록이 바뀔 때 보던 칸을 스스로 찾는 거리. */
private const val COMPOSE_KEEPS = 200

/** 다시 쓰는 칸이 머리글과 사진 사이에서 섞이지 않게 나눈다. */
private enum class ItemType { Header, Photo }

/** [barColor] 는 위쪽 막대의 색이다. 위에 붙은 머리글이 막대와 한 덩어리로 보이게 같은 색을 쓴다. */
@Composable
fun PhotoGrid(items: GridItems, state: LazyGridState, barColor: Color, contentPadding: PaddingValues) {
    KeepPlace(state, items)

    val locale = LocalConfiguration.current.locales[0]
    val dates = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
    val monthNames = remember(locale) { monthFormatter(locale) }
    val thumbnailSize = ThumbnailSize.forCell(LocalWindowInfo.current.containerSize.width / COLUMNS)

    LazyVerticalGrid(
        columns = GridCells.Fixed(COLUMNS),
        state = state,
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        items.photos.months.forEachIndexed { index, (month, photos) ->
            stickyHeader(key = month?.toString() ?: "unknown", contentType = ItemType.Header) {
                val pinned by remember(items, index) {
                    derivedStateOf { items.monthOf(state.firstVisibleItemIndex) == index }
                }
                MonthHeader(month, monthNames, if (pinned) barColor else MaterialTheme.colorScheme.surface)
            }
            items(photos.size, key = { photos[it].mediaStoreId }, contentType = { ItemType.Photo }) {
                PhotoCell(photos[it], items.photos.zone, dates, thumbnailSize)
            }
        }
    }
}

/**
 * 목록이 바뀌어도 화면 맨 위에 보이던 사진을 같은 높이에 둔다. 앱이 끝났다 되살아날 때도 그렇다.
 * Compose 도 같은 열쇠를 찾아 자리를 옮기지만 앞뒤 [COMPOSE_KEEPS] 칸까지만 본다. 맨 위를 보고 있었으면 새 사진이 보이게 맨 위에 둔다.
 */
@Composable
private fun KeepPlace(state: LazyGridState, items: GridItems) {
    val shown = rememberSaveable(state, saver = shownSaver(state)) { Shown() }
    SideEffect {
        val old = shown.items
        shown.items = items
        if (old === items) return@SideEffect
        if (old == null) {
            val (photoId, y) = shown.restored ?: return@SideEffect
            items.itemOf(photoId)?.let { state.requestScrollToItem(it, -y) }
            return@SideEffect
        }
        if (state.isAtTop) {
            state.requestScrollToItem(0)
            return@SideEffect
        }
        val top = state.topPhoto
        val from = top?.index ?: state.firstVisibleItemIndex
        val place = items.placeOf(old, from) ?: return@SideEffect
        // 옮기라고 하면 넘기던 것이 멈춘다.
        if (state.isScrollInProgress && abs(place - from) < COMPOSE_KEEPS) return@SideEffect
        state.requestScrollToItem(place, -(top?.offset?.y ?: -state.firstVisibleItemScrollOffset))
    }
}

/** 화면에 놓인 목록. [restored] 는 되살아나기 전에 맨 위에 보이던 사진의 id 와 높이다. */
private class Shown(val restored: Pair<Long, Int>? = null) {
    var items: GridItems? = null
}

private fun shownSaver(state: LazyGridState) = Saver<Shown, LongArray>(
    save = { state.topPhoto?.takeUnless { state.isAtTop }?.let { longArrayOf(it.key as Long, it.offset.y.toLong()) } },
    restore = { (photoId, y) -> Shown(photoId to y.toInt()) },
)

private val LazyGridState.isAtTop get() = firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private val LazyGridState.topPhoto get() = layoutInfo.visibleItemsInfo.firstOrNull { it.contentType == ItemType.Photo }

@Composable
private fun MonthHeader(month: YearMonth?, names: DateTimeFormatter, background: Color) {
    Text(
        text = month?.format(names) ?: stringResource(R.string.date_unknown),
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
private fun PhotoCell(photo: GridPhoto, zone: ZoneId, dates: DateTimeFormatter, size: ThumbnailSize) {
    val resources = LocalResources.current
    val thumbnail = remember(photo, size) {
        val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, photo.mediaStoreId)
        Thumbnail(uri, photo.dateModifiedUtc, size)
    }
    var broken by remember(thumbnail) { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .semantics {
                contentDescription = photo.dateTakenUtc
                    ?.let { resources.getString(R.string.photo_taken_on, Instant.ofEpochMilli(it).atZone(zone).format(dates)) }
                    ?: resources.getString(R.string.photo_date_unknown)
            },
    ) {
        AsyncImage(
            model = thumbnail,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            onError = { broken = true },
            modifier = Modifier.fillMaxSize(),
        )
        if (broken) {
            Icon(painterResource(R.drawable.ic_broken_image), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun monthFormatter(locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale)
