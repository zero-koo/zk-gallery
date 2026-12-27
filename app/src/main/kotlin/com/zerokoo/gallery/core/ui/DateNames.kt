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

/** [skeleton] 에 적은 것만 그 언어의 차례로 적는다. */
fun dateNames(
    locale: Locale,
    skeleton: String,
): DateTimeFormatter = DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, skeleton), locale)

/** 「1월 14일」 */
@Composable
fun rememberShortDateNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { dateNames(locale, "MMMd") }
}

/** 「1월 14일 수요일」 */
@Composable
fun rememberDayNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { dateNames(locale, "MMMMEEEEd") }
}

/** 「오후 3:07」. 기기를 24시간제로 두면 「15:07」 */
@Composable
fun rememberTimeNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    val hours = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return remember(locale, hours) { dateNames(locale, hours) }
}

/** 「1월」 */
@Composable
fun rememberMonthOnlyNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { dateNames(locale, "LLLL") }
}

/** 「2026년」 */
@Composable
fun rememberYearNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { dateNames(locale, "y") }
}

/** 「2026년 1월」 */
@Composable
fun rememberMonthNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { dateNames(locale, "yMMMM") }
}
