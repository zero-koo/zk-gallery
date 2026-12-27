package com.zerokoo.gallery.core.ui

import android.app.LocaleConfig
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** 언어마다 날짜의 모양은 안드로이드가 갖고 있다. 단위 테스트는 컴퓨터의 자바가 가진 것을 써서 다를 수 있다. */
@RunWith(AndroidJUnit4::class)
class LanguagesOnDeviceTest {
    private val taken = LocalDateTime.of(2026, 1, 14, 15, 7)

    @Test fun dates_follow_each_language() {
        fun dates(language: String) =
            listOf("MMMMEEEEd", "MMMd", "LLLL", "yMMMM", "y").map {
                taken.titled(dateNames(Locale.forLanguageTag(language), it)).replace(Regex("\\s"), " ")
            }
        dates("ja-JP") shouldBe listOf("1月14日水曜日", "1月14日", "1月", "2026年1月", "2026年")
        dates("zh-Hant-TW") shouldBe listOf("1月14日 星期三", "1月14日", "1月", "2026年1月", "2026年")
        dates("es-ES") shouldBe listOf("Miércoles, 14 de enero", "14 ene", "Enero", "Enero de 2026", "2026")
        dates("es-MX") shouldBe listOf("Miércoles, 14 de enero", "14 ene", "Enero", "Enero de 2026", "2026")
    }

    /** 자바의 날짜가 모르는 글자를 시스템의 모양이 쓰면 그 화면에서 앱이 죽는다. */
    @Test fun times_can_be_written_in_every_language() {
        listOf("ko-KR", "en-US", "ja-JP", "zh-Hant-TW", "zh-Hant-HK", "zh-Hant-MO", "zh-Hans-CN", "es-ES", "es-MX", "es-US").forEach {
            val locale = Locale.forLanguageTag(it)
            listOf("hm", "Hm").forEach { hours -> taken.format(dateNames(locale, hours)).isNotBlank() shouldBe true }
            val full = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.FULL, FormatStyle.SHORT).withLocale(locale)
            taken.format(full).isNotBlank() shouldBe true
        }
    }

    @SdkSuppress(minSdkVersion = 33)
    @Test
    fun app_language_settings_list_five_languages() {
        val locales = LocaleConfig(InstrumentationRegistry.getInstrumentation().targetContext).supportedLocales!!
        List(locales.size()) { locales[it].toLanguageTag() } shouldContainExactlyInAnyOrder listOf("en", "es", "ja", "ko", "zh-Hant")
    }
}
