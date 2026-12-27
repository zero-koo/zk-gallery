package com.zerokoo.gallery.meta

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.R
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** 빠진 글은 Android Lint 의 `MissingTranslation` 과 `MissingQuantity` 가 막는다. 여기서는 기기의 언어에 맞는 글이 나오는지 본다. */
@RunWith(RobolectricTestRunner::class)
class LanguagesTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun `기기의 언어로 보이고, 없는 언어와 중국어 간체는 영어로 보인다`() {
        mapOf(
            "ko-rKR" to "사진",
            "ja-rJP" to "写真",
            "zh-rTW" to "相片",
            "zh-rHK" to "相片",
            "zh-rMO" to "相片",
            "b+zh+Hant+US" to "相片",
            "es-rES" to "Fotos",
            "es-rMX" to "Fotos",
            "es-rAR" to "Fotos",
            "b+es+419" to "Fotos",
            "zh-rCN" to "Photos",
            "zh-rSG" to "Photos",
            "en-rGB" to "Photos",
            "fr-rFR" to "Photos",
        ).forEach { (device, photos) ->
            RuntimeEnvironment.setQualifiers(device)
            withClue(device) { app.getString(R.string.photos) shouldBe photos }
        }
    }

    @Test
    fun `장수는 언어의 규칙을 따른다`() {
        fun counts() = listOf(0, 1, 2, 1_234, 1_000_000).map { app.resources.getQuantityString(R.plurals.photo_count, it, it) }
        RuntimeEnvironment.setQualifiers("es-rES")
        counts() shouldBe listOf("0 fotos", "1 foto", "2 fotos", "1.234 fotos", "1.000.000 de fotos")
        RuntimeEnvironment.setQualifiers("ja-rJP")
        counts() shouldBe listOf("0枚", "1枚", "2枚", "1,234枚", "1,000,000枚")
        RuntimeEnvironment.setQualifiers("zh-rTW")
        counts() shouldBe listOf("0 張", "1 張", "2 張", "1,234 張", "1,000,000 張")
    }
}
