package com.zerokoo.gallery.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.TemporalAccessor
import java.util.Locale

/** 제목처럼 홀로 서는 날짜. 달과 요일을 소문자로 쓰는 스페인어 같은 언어에서도 첫 글자는 크게 쓴다. */
fun TemporalAccessor.titled(names: DateTimeFormatter): String = names.format(this).replaceFirstChar { it.titlecase(names.locale) }

/** 「2026년 1월 14일」. [FormatStyle.FULL] 이면 뒤에 요일이 붙는다. */
@Composable
fun rememberDateNames(style: FormatStyle = FormatStyle.LONG): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, style) { DateTimeFormatter.ofLocalizedDate(style).withLocale(locale) }
}

/** 날짜에서 적을 것. 차례와 사이의 글자는 언어가 정한다. */
enum class DateShape(
    private val skeleton: String,
) {
    /** 「1월 14일」 */
    ShortDate("MMMd"),

    /** 「1월 14일 수요일」 */
    Day("MMMMEEEEd"),

    /** 「1월」 */
    MonthOnly("LLLL"),

    /** 「2026년」 */
    Year("y"),

    /** 「2026년 1월」 */
    Month("yMMMM"),

    /** 「오후 3:07」 */
    TimeIn12Hours("hm"),

    /** 「15:07」 */
    TimeIn24Hours("Hm"),
    ;

    fun names(locale: Locale): DateTimeFormatter = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)
}

@Composable
fun rememberDateNames(shape: DateShape): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, shape) { shape.names(locale) }
}

/** 기기의 시간제를 따르는 시각. */
@Composable
fun rememberTimeNames(): DateTimeFormatter =
    rememberDateNames(if (DateFormat.is24HourFormat(LocalContext.current)) DateShape.TimeIn24Hours else DateShape.TimeIn12Hours)

/** 「2026년 1월 14일 수요일 오후 3:07」 */
fun takenNames(locale: Locale): DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT).withLocale(locale)

@Composable
fun rememberTakenNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { takenNames(locale) }
}
