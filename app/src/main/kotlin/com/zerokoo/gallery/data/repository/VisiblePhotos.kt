package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoMonth
import com.zerokoo.gallery.data.model.PhotosByMonth
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** 볼 수 있는 모든 사진을 격자의 순서대로. 사진이 바뀌면 다시 읽고, 그때 하던 읽기는 버린다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun MediaStorePhotoSource.visiblePhotos(): Flow<List<MediaStoreSyncRow>> = revision.mapLatest { untilAnswered(::queryRowsForSync) }

/** 앞날의 사진은 줄을 세울 때 지금으로 보므로 이번 달에 넣는다. 그대로 나누면 같은 달이 여러 번 나올 수 있다. */
internal fun List<GridPhoto>.byMonth(
    zone: ZoneId,
    nowUtcMillis: Long,
): PhotosByMonth {
    val calendar = Months(zone)
    val months = groupBy { photo -> photo.dateTakenUtc?.let { calendar.monthOf(minOf(it, nowUtcMillis)) } }
    return PhotosByMonth(zone, months.map { (month, photos) -> PhotoMonth(month, photos) })
}

/** 사진은 때의 순서로 오므로 앞 사진과 같은 달이면 날짜를 다시 셈하지 않는다. 사진마다 셈하면 버릴 객체가 다섯씩 생긴다. */
private class Months(
    private val zone: ZoneId,
) {
    private class Span(
        val month: YearMonth,
        val millis: LongRange,
    )

    private var last: Span? = null

    fun monthOf(utcMillis: Long): YearMonth {
        last?.let { if (utcMillis in it.millis) return it.month }
        val month = YearMonth.from(Instant.ofEpochMilli(utcMillis).atZone(zone))
        // 자정에 시계를 되돌리는 곳에서는 달이 바뀐 뒤에 앞 달이 다시 온다. 달이 바뀔 때쯤의 사진은 하나씩 셈한다.
        last =
            Span(month, month.atDay(1).startMillis() + REPEATED_MILLIS until month.plusMonths(1).atDay(1).startMillis() - REPEATED_MILLIS)
        return month
    }

    private fun LocalDate.startMillis() = atStartOfDay(zone).toInstant().toEpochMilli()

    private companion object {
        const val REPEATED_MILLIS = 3 * 60 * 60 * 1_000L
    }
}
