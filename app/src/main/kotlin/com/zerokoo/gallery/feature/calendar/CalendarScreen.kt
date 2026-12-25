package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.FastScroller
import com.zerokoo.gallery.core.ui.IndexingNotice
import com.zerokoo.gallery.core.ui.MonthHeader
import com.zerokoo.gallery.core.ui.SmallText
import com.zerokoo.gallery.core.ui.SmallTextOnPhoto
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberMonthNames
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields

private val CellGap = 2.dp

/** 다시 쓰는 줄이 머리글과 주 사이에서 섞이지 않게 나눈다. */
private enum class RowType { Unknown, Header, Week }

/** [onOpenDay] 는 누른 날을 받는다. null 이면 「날짜 모름」이다. */
@Composable
fun CalendarScreen(onOpenDay: (LocalDate?) -> Unit, viewModel: CalendarViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    CalendarContent(state, viewModel::daysIn, onOpenDay)
}

/** [state] 가 null 이면 아직 읽는 중이다. [daysIn] 은 보이는 달만 부른다. */
@Composable
fun CalendarContent(
    state: CalendarUiState?,
    daysIn: (YearMonth) -> StateFlow<Map<LocalDate, DayBucket>?>,
    onOpenDay: (LocalDate?) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]
    val firstDayOfWeek = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    val rows = state?.run { remember(months, unknown != null, firstDayOfWeek) { CalendarRows(months, unknown != null, firstDayOfWeek) } }
    val list = rows?.let { rememberListState(it) }
    val scrolled by remember(list) { derivedStateOf { list?.canScrollBackward == true } }
    TitledScreen(stringResource(R.string.calendar), scrolled) { barColor, listPadding ->
        if (state != null && rows != null && list != null) {
            Column(Modifier.background(barColor)) {
                state.indexPercent?.let { IndexingNotice(it) }
                WeekdayNames(firstDayOfWeek)
            }
            Box {
                MonthList(rows, state.unknown, daysIn, onOpenDay, list, barColor, listPadding)
                CalendarFastScroller(rows, list)
            }
        }
    }
}

/**
 * 보던 자리를 줄의 번호가 아니라 달로 남긴다. 앱이 끝난 사이에 위에 달이나 「날짜 모름」이 생겨도 보던 달이 나온다.
 * 맨 위를 보고 있었으면 남기지 않아 새로 생긴 것이 보인다.
 */
@Composable
private fun rememberListState(rows: CalendarRows): LazyListState {
    val saver = remember(rows) {
        listSaver<LazyListState, Any>(
            save = { list ->
                val month = rows.monthOf(list.firstVisibleItemIndex)
                if (month < 0 || (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0)) {
                    emptyList()
                } else {
                    listOf("${rows.months[month]}", list.firstVisibleItemIndex - rows.startOf(month), list.firstVisibleItemScrollOffset)
                }
            },
            restore = { (month, line, offset) -> LazyListState(rows.rowOf(YearMonth.parse(month as String), line as Int), offset as Int) },
        )
    }
    return rememberSaveable(saver = saver) { LazyListState() }
}

@Composable
private fun BoxScope.CalendarFastScroller(rows: CalendarRows, list: LazyListState) {
    val measure by remember(list) { derivedStateOf { list.measured() } }
    val heights = measure?.let { remember(rows, it) { CalendarHeights(rows, it) } } ?: return
    val month by remember(rows) { derivedStateOf { rows.monthOf(list.firstVisibleItemIndex) } }
    val monthNames = rememberMonthNames()
    FastScroller(
        heights = heights,
        list = list,
        firstHeight = { heights.heightOf(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) },
        onScrollTo = list::requestScrollToItem,
        month = { rows.months.getOrNull(month)?.format(monthNames) ?: stringResource(R.string.date_unknown) },
    )
}

/** 놓인 머리글과 주가 하나씩은 있어야 크기를 안다. 「날짜 모름」은 보이지 않으면 한 주의 높이로 본다. */
private fun LazyListState.measured(): CalendarMeasure? {
    val sizes = layoutInfo.visibleItemsInfo.associate { it.contentType to it.size }
    val header = sizes[RowType.Header] ?: return null
    val week = sizes[RowType.Week] ?: return null
    return CalendarMeasure(
        viewport = layoutInfo.viewportSize.height - layoutInfo.afterContentPadding,
        unknown = sizes[RowType.Unknown] ?: week,
        header = header,
        week = week,
    )
}

/** 날짜마다 요일까지 읽으므로 낭독기는 여기에 멈추지 않는다. */
@Composable
private fun WeekdayNames(first: DayOfWeek) {
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
        repeat(7) {
            SmallText(
                text = first.plus(it.toLong()).getDisplayName(TextStyle.SHORT, locale),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).semantics { hideFromAccessibility() },
            )
        }
    }
}

@Composable
private fun MonthList(
    rows: CalendarRows,
    unknown: DayBucket?,
    daysIn: (YearMonth) -> StateFlow<Map<LocalDate, DayBucket>?>,
    onOpenDay: (LocalDate?) -> Unit,
    list: LazyListState,
    barColor: Color,
    contentPadding: PaddingValues,
) {
    val monthNames = rememberMonthNames()
    val dates = rememberDateNames(FormatStyle.FULL)
    val coverSize = ThumbnailSize.forCell(LocalWindowInfo.current.containerSize.width / 7)
    // 위에 「날짜 모름」이나 앞날의 달이 생기면 LazyColumn 은 보던 달에 남는다. 맨 위를 보고 있었으면 새로 생긴 것을 보여 준다.
    SideEffect {
        if (list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0) list.requestScrollToItem(0)
    }
    LazyColumn(state = list, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        if (unknown != null) {
            item(key = "unknown", contentType = RowType.Unknown) { UnknownRow(unknown, coverSize) { onOpenDay(null) } }
        }
        rows.months.forEachIndexed { index, month ->
            val weeks = rows.weeks[index]
            stickyHeader(key = "$month", contentType = RowType.Header) {
                val days by daysIn(month).collectAsStateWithLifecycle()
                val pinned by remember(rows) { derivedStateOf { rows.monthOf(list.firstVisibleItemIndex) == index } }
                MonthHeader(
                    name = month.format(monthNames),
                    background = if (pinned) barColor else MaterialTheme.colorScheme.surface,
                    color = emptyDayColor(days),
                )
            }
            items(weeks.count, key = { "$month $it" }, contentType = { RowType.Week }) { week ->
                val days by daysIn(month).collectAsStateWithLifecycle()
                Row(Modifier.padding(bottom = CellGap), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
                    weeks.days(week).forEach { date ->
                        val cell = Modifier.weight(1f).aspectRatio(1f)
                        val day = days?.get(date)
                        when {
                            date == null -> Spacer(cell)
                            day != null -> DayCell(date, day, dates, coverSize, cell) { onOpenDay(date) }
                            else -> {
                                val name = date.format(dates)
                                val description = if (days == null) name else stringResource(R.string.day_without_photos, name)
                                EmptyDay(date.dayOfMonth, description, emptyDayColor(days), cell)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun emptyDayColor(days: Map<LocalDate, DayBucket>?): Color =
    MaterialTheme.colorScheme.run { if (days?.isEmpty() == true) onSurfaceVariant else onSurface }

@Composable
private fun UnknownRow(unknown: DayBucket, coverSize: ThumbnailSize, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CellGap),
        modifier = Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) {
        Cover(unknown.cover, coverSize, Modifier.weight(1f).aspectRatio(1f))
        Column(Modifier.weight(6f).padding(horizontal = 16.dp, vertical = 4.dp)) {
            Text(stringResource(R.string.date_unknown), style = MaterialTheme.typography.bodyLarge)
            Text(
                text = pluralStringResource(R.plurals.photo_count, unknown.count, unknown.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyDay(number: Int, description: String, color: Color, modifier: Modifier) {
    Box(modifier.semantics { contentDescription = description }) {
        SmallText(localNumber(number), color, Modifier.clearAndSetSemantics {}.padding(horizontal = 4.dp))
    }
}

@Composable
private fun DayCell(date: LocalDate, day: DayBucket, dates: DateTimeFormatter, coverSize: ThumbnailSize, modifier: Modifier, onClick: () -> Unit) {
    val resources = LocalResources.current
    Box(
        modifier
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = resources.getQuantityString(R.plurals.day_with_photos, day.count, date.format(dates), day.count) },
    ) {
        Cover(day.cover, coverSize, Modifier.fillMaxSize())
        // 글자를 크게 해도 날짜와 장수가 겹치지 않게 반씩 나눠 쓴다.
        Column(Modifier.fillMaxSize()) {
            OnCover(localNumber(date.dayOfMonth), Alignment.TopStart)
            if (day.count > 1) OnCover(localNumber(day.count), Alignment.BottomEnd)
        }
    }
}

@Composable
private fun Cover(photo: GridPhoto, size: ThumbnailSize, modifier: Modifier) =
    ThumbnailImage(remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) }, modifier)

@Composable
private fun ColumnScope.OnCover(text: String, alignment: Alignment) {
    Box(Modifier.weight(1f).fillMaxWidth().clearAndSetSemantics {}, contentAlignment = alignment) {
        SmallTextOnPhoto(text)
    }
}

@Composable
private fun localNumber(number: Int): String = String.format(LocalConfiguration.current.locales[0], "%,d", number)
