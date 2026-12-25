package com.zerokoo.gallery.data.mediastore

import io.kotest.assertions.withClue
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.Test

class ExifPlaceTest {

    @Test fun `도 분 초를 도로 바꾸고 남쪽과 서쪽은 음수다`() {
        val place = exifPlace("10/1,30/1,3600/100", "S", "20/1,15/1,0/1", "W")!!
        place.latitude shouldBe (-10.51 plusOrMinus 1e-9)
        place.longitude shouldBe (-20.25 plusOrMinus 1e-9)
    }

    @Test fun `적도나 본초 자오선 위의 사진은 곳이 있다`() {
        exifPlace("0/1,0/1,0/1", "N", "20/1,0/1,0/1", "E")?.longitude shouldBe 20.0
        exifPlace("10/1,0/1,0/1", "N", "0/1,0/1,0/1", "E")?.latitude shouldBe 10.0
    }

    @Test fun `가려졌거나 틀린 값은 곳이 아니다`() {
        val ten = "10/1,0/1,0/1"
        val zero = "0/1,0/1,0/1"
        listOf(
            "가린 값" to exifPlace(zero, "N", zero, "E"),
            "없음" to exifPlace(null, null, null, null),
            "경도만 없음" to exifPlace(ten, "N", null, null),
            "방향 없음" to exifPlace(ten, null, ten, "E"),
            "모르는 방향" to exifPlace(ten, "X", ten, "E"),
            "0 으로 나눔" to exifPlace("0/0,0/0,0/0", "N", ten, "E"),
            "범위 밖의 위도" to exifPlace("91/1,0/1,0/1", "N", ten, "E"),
            "범위 밖의 경도" to exifPlace(ten, "N", "181/1,0/1,0/1", "E"),
            "음수" to exifPlace("-10/1,0/1,0/1", "N", ten, "E"),
            "글자" to exifPlace("abc", "N", ten, "E"),
            "모자란 값" to exifPlace("10/1", "N", ten, "E"),
        ).forEach { (what, place) -> withClue(what) { place shouldBe null } }
    }
}
