package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.ui.MonthHeader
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
    val list = rememberLazyListState()
    val scrolled by remember { derivedStateOf { list.canScrollBackward } }
    val locale = LocalConfiguration.current.locales[0]
    val firstDayOfWeek = remember(locale) { WeekFields.of(locale).firstDayOfWeek }
    TitledScreen(stringResource(R.string.calendar), scrolled) { barColor, listPadding ->
        if (state != null) {
            WeekdayNames(firstDayOfWeek, Modifier.background(barColor))
            MonthList(state, daysIn, onOpenDay, firstDayOfWeek, list, barColor, listPadding)
        }
    }
}

/** 날짜마다 요일까지 읽으므로 낭독기는 여기에 멈추지 않는다. */
@Composable
private fun WeekdayNames(first: DayOfWeek, modifier: Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    Row(modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(CellGap)) {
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
    state: CalendarUiState,
    daysIn: (YearMonth) -> StateFlow<Map<LocalDate, DayBucket>?>,
    onOpenDay: (LocalDate?) -> Unit,
    firstDayOfWeek: DayOfWeek,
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
        var next = 0
        if (state.unknown != null) {
            item(key = "unknown", contentType = RowType.Unknown) { UnknownRow(state.unknown, coverSize) { onOpenDay(null) } }
            next++
        }
        state.months.forEach { month ->
            val weeks = MonthWeeks(month, firstDayOfWeek)
            val rows = next..next + weeks.count
            next = rows.last + 1
            stickyHeader(key = "$month", contentType = RowType.Header) {
                val days by daysIn(month).collectAsStateWithLifecycle()
                val pinned by remember(rows) { derivedStateOf { list.firstVisibleItemIndex in rows } }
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

/** 표지의 밝기를 알 수 없으므로 글 뒤에만 어두운 바탕을 깐다. */
@Composable
private fun ColumnScope.OnCover(text: String, alignment: Alignment) {
    Box(Modifier.weight(1f).fillMaxWidth().clearAndSetSemantics {}, contentAlignment = alignment) {
        SmallText(
            text = text,
            color = Color.White,
            modifier = Modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.6f)).padding(horizontal = 4.dp),
        )
    }
}

/** 칸은 글자 크기를 따라 커지지 않는다. 넘치면 들어갈 때까지만 줄인다. */
@Composable
private fun SmallText(text: String, color: Color, modifier: Modifier) {
    val style = MaterialTheme.typography.labelMedium
    Text(
        text = text,
        color = color,
        style = style,
        textAlign = TextAlign.Center,
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = style.fontSize),
        modifier = modifier,
    )
}

@Composable
private fun localNumber(number: Int): String = String.format(LocalConfiguration.current.locales[0], "%,d", number)
