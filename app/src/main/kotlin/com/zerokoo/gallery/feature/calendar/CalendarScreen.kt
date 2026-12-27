package com.zerokoo.gallery.feature.calendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.core.theme.DateNumber
import com.zerokoo.gallery.core.ui.FastScroller
import com.zerokoo.gallery.core.ui.IndexingNotice
import com.zerokoo.gallery.core.ui.SmallText
import com.zerokoo.gallery.core.ui.ThumbnailImage
import com.zerokoo.gallery.core.ui.TitledScreen
import com.zerokoo.gallery.core.ui.currentScreenWidth
import com.zerokoo.gallery.core.ui.glass.Glass
import com.zerokoo.gallery.core.ui.glass.GlassKind
import com.zerokoo.gallery.core.ui.glass.backdropSource
import com.zerokoo.gallery.core.ui.glass.rememberBackdrop
import com.zerokoo.gallery.core.ui.localNumber
import com.zerokoo.gallery.core.ui.rememberDateNames
import com.zerokoo.gallery.core.ui.rememberMonthNames
import com.zerokoo.gallery.core.ui.rememberMonthOnlyNames
import com.zerokoo.gallery.core.ui.rememberYearNames
import com.zerokoo.gallery.core.ui.titled
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.contentUri
import kotlinx.coroutines.flow.StateFlow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import kotlin.math.roundToInt

private val SideMargin = 12.dp

/** 첫 주에 있는 오늘의 물방울이 목록의 위에서 잘리지 않게 비운다. */
private val TopRoom = 4.dp
private val CellMargin = 3.dp
private val CellShape = RoundedCornerShape(20.dp)

/** 오늘의 물방울이 칸 밖으로 나온 만큼. */
private val DropletOverhang = 5.dp

/** 칸의 너비를 높이로 나눈 것. 펼친 화면에서는 한 달이 화면에 들어오게 낮춘다. */
private val cellRatio @Composable get() = if (currentScreenWidth() == ScreenWidth.Narrow) 0.94f else 1.3f

/** 달 머리글의 높이. 빠른 넘기기가 놓아 보지 않고 세므로 기기의 글자 크기로 정한다. */
private val headerHeight @Composable get() = 28.dp + with(LocalDensity.current) { 28.sp.toDp() }

/** 「날짜 모름」의 높이. 주와 같고, 기기의 글자가 커서 두 줄이 넘치면 그만큼 높다. */
@Composable
private fun unknownHeight(weekHeight: Dp) = maxOf(weekHeight, 12.dp + with(LocalDensity.current) { 24.sp.toDp() + 20.sp.toDp() })

/** 다시 쓰는 줄이 머리글과 주 사이에서 섞이지 않게 나눈다. */
internal enum class RowType { Unknown, Header, Week }

/** [onOpenDay] 는 누른 날을 받는다. null 이면 「날짜 모름」이다. */
@Composable
fun CalendarScreen(
    onOpenDay: (LocalDate?) -> Unit,
    viewModel: CalendarViewModel = hiltViewModel(),
) {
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
    val list = rows?.let { rememberLazyListState() }
    val scrolled by remember(list) { derivedStateOf { list?.canScrollForward == true } }
    val top by remember(rows, list) { derivedStateOf { list?.topMonth(rows) } }
    // 글자가 크면 긴 달 이름이 들어가게 해를 뺀다. 빠른 넘기기의 표에는 해가 있다.
    val showsYear = LocalDensity.current.fontScale <= 1.3f || currentScreenWidth() == ScreenWidth.Wide
    TitledScreen(
        title = top?.titled(rememberMonthOnlyNames()) ?: stringResource(R.string.calendar),
        scrolled = scrolled,
        actions = { top?.let { month -> MonthCount(daysIn(month), Year.from(month).takeIf { showsYear }) } },
    ) { barColor, listPadding ->
        if (state != null && rows != null && list != null) {
            Column(Modifier.background(barColor)) {
                state.indexing?.percentToTell?.let { IndexingNotice(it) }
                WeekdayNames(firstDayOfWeek)
            }
            val seen = rememberSeenPlace(list)
            BoxWithConstraints {
                val backdrop = rememberBackdrop()
                val weekHeight =
                    with(LocalDensity.current) {
                        ((constraints.maxWidth - 2 * SideMargin.roundToPx()).coerceAtLeast(0) / 7 / cellRatio).roundToInt()
                    }
                // 메뉴가 옮겨 가는 동안 너비가 없을 때가 있다. 그때 놓으면 보던 자리를 잃는다.
                if (weekHeight == 0) return@BoxWithConstraints
                val headerPx = with(LocalDensity.current) { headerHeight.roundToPx() }
                val unknownPx = with(LocalDensity.current) { unknownHeight(weekHeight.toDp()).roundToPx() }
                val viewport =
                    constraints.maxHeight - with(LocalDensity.current) { (TopRoom + listPadding.calculateBottomPadding()).roundToPx() }
                val measure = CalendarMeasure(viewport, unknownPx, headerPx, weekHeight)
                val heights = remember(rows, measure) { CalendarHeights(rows, measure) }
                SideEffect { seen.keep(list, heights) }
                Box(Modifier.backdropSource(backdrop).background(MaterialTheme.colorScheme.surface)) {
                    MonthList(
                        rows,
                        state,
                        daysIn,
                        onOpenDay,
                        list,
                        contentPadding = PaddingValues(top = TopRoom, bottom = listPadding.calculateBottomPadding()),
                        weekHeight = with(LocalDensity.current) { weekHeight.toDp() },
                    )
                }
                val monthNames = rememberMonthNames()
                FastScroller(
                    heights = heights,
                    list = list,
                    backdrop = backdrop,
                    firstHeight = { heights.heightOf(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset) },
                    onScrollTo = list::requestScrollToItem,
                    month = { top?.titled(monthNames).orEmpty() },
                )
            }
        }
    }
}

/** 날짜마다 요일까지 읽으므로 낭독기는 여기에 멈추지 않는다. */
@Composable
private fun WeekdayNames(first: DayOfWeek) {
    val locale = LocalConfiguration.current.locales[0]
    Row(Modifier.fillMaxWidth().padding(horizontal = SideMargin, vertical = 6.dp)) {
        repeat(7) { days ->
            SmallText(
                text = first.plus(days.toLong()).getDisplayName(TextStyle.SHORT, locale),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f).semantics { hideFromAccessibility() },
            )
        }
    }
}

@Composable
private fun MonthList(
    rows: CalendarRows,
    state: CalendarUiState,
    daysIn: (YearMonth) -> StateFlow<Map<LocalDate, DayBucket>?>,
    onOpenDay: (LocalDate?) -> Unit,
    list: LazyListState,
    contentPadding: PaddingValues,
    weekHeight: Dp,
) {
    val dates = rememberDateNames(FormatStyle.FULL)
    val coverSize = ThumbnailSize.forCell(LocalWindowInfo.current.containerSize.width / 7)
    LazyColumn(
        state = list,
        contentPadding = contentPadding,
        reverseLayout = true,
        // 달이 적으면 제목 아래에 붙인다. 첫 색인을 만드는 동안에는 오래된 달이 더해져도 보던 달이 밀리지 않게 아래에 둔다.
        verticalArrangement = if (state.indexing != null) Arrangement.Bottom else Arrangement.Top,
        modifier = Modifier.fillMaxSize(),
    ) {
        if (state.unknown != null) {
            item(key = "unknown", contentType = RowType.Unknown) {
                UnknownRow(state.unknown, coverSize, unknownHeight(weekHeight)) { onOpenDay(null) }
            }
        }
        rows.months.forEachIndexed { index, month ->
            val weeks = rows.weeks[index]
            items(weeks.count, key = { "$month ${weeks.count - 1 - it}" }, contentType = { RowType.Week }) { fromLast ->
                val days by daysIn(month).collectAsStateWithLifecycle()
                val inWeek = weeks.days(weeks.count - 1 - fromLast)
                // 물방울이 아래 주의 사진에 덮이지 않게 한다.
                Row(Modifier.zIndex(if (state.today in inWeek) 1f else 0f).height(weekHeight).padding(horizontal = SideMargin)) {
                    inWeek.forEach { date ->
                        val isToday = date == state.today
                        val cell =
                            Modifier
                                .zIndex(if (isToday) 1f else 0f)
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(CellMargin)
                        val day = days?.get(date)
                        when {
                            date == null -> {
                                Spacer(cell)
                            }

                            day != null -> {
                                DayCell(date, day, dates, coverSize, isToday, onClick = { onOpenDay(date) }, modifier = cell)
                            }

                            else -> {
                                val name = date.format(dates)
                                val description = if (days == null) name else stringResource(R.string.day_without_photos, name)
                                EmptyDay(date.dayOfMonth, description, isToday, cell)
                            }
                        }
                    }
                }
            }
            if (rows.hasHeader(index)) {
                item(key = "$month", contentType = RowType.Header) {
                    MonthHeader(month, daysIn(month), Year.from(month).takeIf { rows.months[index + 1].year != month.year })
                }
            }
        }
    }
}

/** 낭독기는 「5월, 132장」으로 한 번에 읽는다. [year] 는 바로 위의 달과 해가 다를 때만 있다. */
@Composable
private fun MonthHeader(
    month: YearMonth,
    days: StateFlow<Map<LocalDate, DayBucket>?>,
    year: Year?,
) {
    val shown by days.collectAsStateWithLifecycle()
    Row(
        verticalAlignment = Alignment.Bottom,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(headerHeight)
                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp)
                .semantics(mergeDescendants = true) { heading() },
    ) {
        Text(
            text = month.titled(rememberMonthOnlyNames()),
            style = MaterialTheme.typography.headlineSmall,
            color = emptyDayColor(shown),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        MonthCount(days, year)
    }
}

/** 「2026년 · 132장」. [year] 가 null 이면 장수만 적는다. */
@Composable
private fun MonthCount(
    days: StateFlow<Map<LocalDate, DayBucket>?>,
    year: Year?,
) {
    val shown by days.collectAsStateWithLifecycle()
    val count = shown?.values?.sumOf { it.count } ?: 0
    Text(
        text =
            listOfNotNull(
                year?.format(rememberYearNames()),
                if (count > 0) pluralStringResource(R.plurals.photo_count, count, count) else null,
            ).joinToString(" · "),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

@Composable
private fun emptyDayColor(days: Map<LocalDate, DayBucket>?): Color =
    MaterialTheme.colorScheme.run { if (days?.isEmpty() == true) onSurfaceVariant else onSurface }

@Composable
private fun UnknownRow(
    unknown: DayBucket,
    coverSize: ThumbnailSize,
    height: Dp,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier =
            Modifier
                .fillMaxWidth()
                .height(height)
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = SideMargin),
    ) {
        Cover(
            unknown.cover,
            coverSize,
            Modifier
                .weight(1f)
                .aspectRatio(cellRatio)
                .padding(CellMargin)
                .clip(CellShape),
        )
        Column(Modifier.weight(6f).padding(horizontal = 12.dp)) {
            Text(stringResource(R.string.date_unknown), style = MaterialTheme.typography.titleMedium, maxLines = 1)
            Text(
                text = pluralStringResource(R.plurals.photo_count, unknown.count, unknown.count),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun EmptyDay(
    number: Int,
    description: String,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val today = stringResource(R.string.today)
    Box(
        modifier.semantics {
            contentDescription = description
            if (isToday) stateDescription = today
        },
    ) {
        if (isToday) Today { Box(it.background(MaterialTheme.colorScheme.surface)) }
        DayNumber(number, MaterialTheme.colorScheme.run { if (isToday) primary else onSurfaceVariant })
    }
}

@Composable
private fun DayCell(
    date: LocalDate,
    day: DayBucket,
    dates: DateTimeFormatter,
    coverSize: ThumbnailSize,
    isToday: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val resources = LocalResources.current
    val today = stringResource(R.string.today)
    val touches = remember { MutableInteractionSource() }
    Box(
        modifier
            .then(if (isToday) Modifier else Modifier.clip(CellShape).indication(touches, ripple()))
            .clickable(touches, indication = null, role = Role.Button, onClick = onClick)
            .semantics {
                testTag = "day-$date"
                contentDescription = resources.getQuantityString(R.plurals.day_with_photos, day.count, date.format(dates), day.count)
                if (isToday) stateDescription = today
            },
    ) {
        if (isToday) {
            Today(Modifier.indication(touches, ripple())) { Cover(day.cover, coverSize, it.numberShade(below = DropletOverhang)) }
        } else {
            Cover(day.cover, coverSize, Modifier.fillMaxSize().numberShade())
        }
        DayNumber(date.dayOfMonth, Color.White)
    }
}

/** 사진의 밝기를 알 수 없으므로 숫자가 놓이는 높이까지 어둡게 하고 그 위에서 옅어진다. [below] 는 그림이 칸 아래로 나온 만큼이다. */
@Composable
private fun Modifier.numberShade(below: Dp = 0.dp): Modifier {
    val scrim = MaterialTheme.colorScheme.scrim
    val number = with(LocalDensity.current) { (below + NumberMargin + NumberSize.toDp()).toPx() }
    return drawWithContent {
        drawContent()
        val top = size.height - number
        drawRect(
            Brush.verticalGradient(
                0f to scrim.copy(alpha = 0f),
                0.3f to scrim.copy(alpha = 0.6f),
                1f to scrim.copy(alpha = 0.7f),
                startY = top - number * 0.42f,
                endY = size.height,
            ),
        )
    }
}

private val NumberSize = 18.sp
private val NumberMargin = 3.dp

/** 오늘은 볼록한 물방울 안에 있다. 물방울이 칸보다 커서 사진도 그만큼 크게 깔고 그 안에서만 휜다. */
@Composable
private fun BoxScope.Today(
    modifier: Modifier = Modifier,
    photo: @Composable (Modifier) -> Unit,
) {
    val backdrop = rememberBackdrop()
    val bounds =
        Modifier.matchParentSize().layout { measurable, constraints ->
            val over = DropletOverhang.roundToPx()
            val placeable = measurable.measure(Constraints.fixed(constraints.maxWidth + 2 * over, constraints.maxHeight + 2 * over))
            layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(-over, -over) }
        }
    photo(bounds.clip(RoundedCornerShape(DropletRadius)).backdropSource(backdrop))
    Glass(backdrop, DropletRadius, bounds, GlassKind.Droplet) {}
    Box(bounds.clip(RoundedCornerShape(DropletRadius)).then(modifier))
}

private val DropletRadius = 26.dp

/** 칸은 글자 크기를 따라 커지지 않으므로, 넘치면 들어갈 때까지만 줄인다. */
@Composable
private fun BoxScope.DayNumber(
    number: Int,
    color: Color,
) {
    BasicText(
        text = localNumber(number),
        style = DateNumber.copy(color = color, textAlign = TextAlign.Center),
        maxLines = 1,
        autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = NumberSize),
        modifier =
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = NumberMargin)
                .clearAndSetSemantics {},
    )
}

@Composable
private fun Cover(
    photo: GridPhoto,
    size: ThumbnailSize,
    modifier: Modifier = Modifier,
) = ThumbnailImage(remember(photo, size) { Thumbnail(photo.contentUri, photo.dateModifiedUtc, size) }, modifier)
