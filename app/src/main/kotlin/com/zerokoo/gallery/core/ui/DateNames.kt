package com.zerokoo.gallery.core.ui

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** 「2026년 1월 14일」. [FormatStyle.FULL] 이면 뒤에 요일이 붙는다. */
@Composable
fun rememberDateNames(style: FormatStyle = FormatStyle.LONG): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, style) { DateTimeFormatter.ofLocalizedDate(style).withLocale(locale) }
}

/** 「1월 14일」 */
@Composable
fun rememberShortDateNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale) }
}

/** 「1월 14일 수요일」 */
@Composable
fun rememberDayNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMEEEEd"), locale) }
}

/** 「오후 3:07」. 기기를 24시간제로 두면 「15:07」 */
@Composable
fun rememberTimeNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    val hours = if (DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    return remember(locale, hours) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, hours), locale) }
}

/** 「1월」 */
@Composable
fun rememberMonthOnlyNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "LLLL"), locale) }
}

/** 「2026년」 */
@Composable
fun rememberYearNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "y"), locale) }
}

/** 「2026년 1월」 */
@Composable
fun rememberMonthNames(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "yMMMM"), locale) }
}
