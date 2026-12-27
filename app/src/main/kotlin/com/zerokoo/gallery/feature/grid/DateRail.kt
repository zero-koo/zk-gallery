package com.zerokoo.gallery.feature.grid

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.zerokoo.gallery.R
import com.zerokoo.gallery.core.theme.DateNumber
import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.math.roundToInt
import java.time.format.TextStyle as NameStyle

/** 날짜가 서는 너비. */
internal val RailWidth = 52.dp

/** 숫자의 글꼴은 위에도 빈 데가 있어 이만큼만 띄운다. */
private val TopMargin = 1.dp
private val SideMargin = 2.dp
private val NumberSize = 30.dp
private val NameSize = 12.dp
private val NameHeight = 17.dp

/** 날짜가 제목 뒤로 이만큼 올라가면 다 옅어진다. */
private val FadeHeight = 16.dp

/** 숫자와 요일 사이. 칸이 작으면 여기부터 줄인다. */
private val NameGap = 8.dp

/** 글자를 키우지 않은 숫자와 요일의 높이. */
private val LabelHeight = NumberSize + NameHeight

/** 일본어와 중국어는 낱말 사이를 띄우지 않아, 나눌 자리에 너비가 없는 빈칸을 둔다. */
private val LineBreaks = Regex("[ \u200B]")

/** 서른한 날과 일곱 요일. */
private const val KEPT_TEXTS = 48

/**
 * 격자의 왼쪽에 서는 날짜. 그날의 사진을 넘기는 동안 [insetTop] 아래에 머물다가 그날의 끝과 함께 올라간다.
 * 하루에 한 장씩이어도 넘길 때 새로 만드는 것이 없게 칸마다 두지 않고 한 번에 그린다. 사진마다 날짜를 읽으므로 낭독기에는 없다.
 * [cell] 은 칸의 한 변이다. 글자를 크게 해도 한 줄뿐인 날의 높이를 넘지 않게 한다.
 */
@Composable
internal fun DateRail(
    items: GridItems,
    state: LazyGridState,
    cell: Float,
    insetStart: Dp,
    insetTop: Dp,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val direction = LocalLayoutDirection.current
    val texts = rememberRailTexts(cell)
    val today = items.photos.today
    Canvas(modifier) {
        val fromStart = (insetStart + SideMargin + RailWidth / 2).toPx()
        val center = if (direction == LayoutDirection.Ltr) fromStart else size.width - fromStart
        forEachDay(state.layoutInfo.visibleItemsInfo, items, PhotoGap.roundToPx()) { day, top, bottom ->
            val date = items.photos.days[day].date
            val label = texts.of(date)
            val under = labelTop(top, bottom, texts.height)
            // 제목의 글과 겹치기 전에 옅어진다.
            val alpha = (1f + under / FadeHeight.toPx()).coerceIn(0f, 1f)
            var y = insetTop.toPx() + under + TopMargin.toPx()
            label.forEachIndexed { line, text ->
                val color =
                    when {
                        date == null || line > 0 -> colors.onSurfaceVariant
                        date == today -> colors.primary
                        else -> colors.onSurface
                    }
                drawText(text, color, Offset(center - text.size.width / 2f, y), alpha)
                y += texts.nameFrom
            }
        }
    }
}

/** 그날의 사진이 [top] 부터 [bottom] 까지 놓였을 때 날짜의 위쪽 끝. 모두 제목 아래에서 잰 높이다. */
internal fun labelTop(
    top: Int,
    bottom: Int,
    label: Int,
): Int = minOf(maxOf(top, 0), bottom - label)

/** 보이는 날마다 사진의 위와 아래를 준다. 위나 아래가 화면 밖이면 아주 멀리 있는 것으로 친다. */
private inline fun forEachDay(
    seen: List<LazyGridItemInfo>,
    items: GridItems,
    gap: Int,
    onDay: (day: Int, top: Int, bottom: Int) -> Unit,
) {
    var at = 0
    while (at < seen.size) {
        val first = seen[at]
        val day = items.dayOf(first.index)
        while (at < seen.size && items.dayOf(seen[at].index) == day) at++
        val last = seen[at - 1]
        // 틈만 남은 날은 사진이 이미 다 지나갔다.
        if (first.contentType == ItemType.Gap) continue
        onDay(
            day,
            if (first.index == items.startOf(day)) first.offset.y else Int.MIN_VALUE,
            if (last.contentType == ItemType.Gap) last.offset.y - gap else Int.MAX_VALUE,
        )
    }
}

/** [height] 는 날짜 하나의 높이, [nameFrom] 은 숫자의 위에서 요일까지다. */
private class RailTexts(
    val height: Int,
    val nameFrom: Float,
    val of: (date: LocalDate?) -> List<TextLayoutResult>,
)

@Composable
private fun rememberRailTexts(cell: Float): RailTexts {
    val density = LocalDensity.current
    val locale = LocalConfiguration.current.locales[0]
    val measurer = rememberTextMeasurer(KEPT_TEXTS)
    val name = MaterialTheme.typography.labelMedium
    val unknown = stringResource(R.string.date_unknown)
    return remember(density, locale, measurer, name, unknown, cell) {
        with(density) {
            val weekdays = DayOfWeek.entries.associateWith { it.getDisplayName(NameStyle.SHORT, locale) }
            val numbers = List(32) { String.format(locale, "%d", it) }
            val room = (RailWidth - SideMargin * 2).roundToPx()
            val plain = name.copy(fontSize = NameSize.toSp(), lineHeight = NameHeight.toSp())
            val twoLines = unknown.replace(LineBreaks, "\n")
            val widest =
                maxOf(
                    (weekdays.values + twoLines).maxOf { measurer.width(it, plain) },
                    // 이 글꼴의 숫자는 너비가 저마다 다르다.
                    numbers.maxOf { measurer.width(it, DateNumber.copy(fontSize = NumberSize.toSp())) },
                )
            val high = cell - TopMargin.toPx()
            val scale = minOf(fontScale, high / LabelHeight.toPx(), room / widest.toFloat()).coerceAtLeast(0f)
            val gap = (NameGap * scale).toPx().coerceIn(0f, (high - (LabelHeight * scale).toPx()).coerceAtLeast(0f))
            val number = DateNumber.copy(fontSize = (NumberSize * scale).toSp(), lineHeight = (NumberSize * scale).toSp())
            val small =
                name.copy(fontSize = (NameSize * scale).toSp(), lineHeight = (NameHeight * scale).toSp(), textAlign = TextAlign.Center)
            RailTexts(((TopMargin + LabelHeight * scale).toPx() + gap).roundToInt(), (NumberSize * scale).toPx() + gap) { date ->
                if (date == null) {
                    listOf(measurer.measure(twoLines, small))
                } else {
                    listOf(measurer.measure(numbers[date.dayOfMonth], number), measurer.measure(weekdays.getValue(date.dayOfWeek), small))
                }
            }
        }
    }
}

private fun TextMeasurer.width(
    text: String,
    style: TextStyle,
): Int = measure(text, style, softWrap = false).size.width
