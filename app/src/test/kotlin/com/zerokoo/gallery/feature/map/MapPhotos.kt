package com.zerokoo.gallery.feature.map

import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.support.placed
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** 만든 바다 위의 도시. 진짜 사람이나 사진의 자리가 아니다. */
private const val LATITUDE = 12.0
private const val LONGITUDE = -30.0

/** 확대 13 에서 여섯 묶음으로 나뉘는 사진 523장. 셋째는 28장이고 모두 올해 12월 25일에 찍었다. */
val CITY: List<PlacedPhoto> =
    buildList {
        fun spot(
            count: Int,
            north: Double,
            east: Double,
            last: LocalDate,
            everyDays: Long,
        ) = repeat(count) { i ->
            val day = last.minusDays(i * everyDays)
            val taken = day.atTime(3, 0).toInstant(ZoneOffset.UTC).toEpochMilli() - i
            add(placed(size + 1L, LATITUDE + north, LONGITUDE + east, taken))
        }
        spot(214, 0.0, 0.0, LocalDate.of(2026, 12, 20), 4)
        spot(86, 0.022, -0.022, LocalDate.of(2026, 11, 3), 1)
        spot(28, 0.02, 0.02, LocalDate.of(2026, 12, 25), 0)
        spot(132, -0.022, -0.02, LocalDate.of(2025, 8, 9), 2)
        spot(62, -0.016, 0.02, LocalDate.of(2024, 5, 1), 0)
        spot(1, -0.036, 0.0, LocalDate.of(2023, 1, 1), 1)
    }.sortedByDescending { it.dateTakenUtc }

val CHRISTMAS = FixedTimeProvider(Clock.fixed(LocalDate.of(2026, 12, 25).atTime(5, 0).toInstant(ZoneOffset.UTC), ZoneOffset.UTC))
