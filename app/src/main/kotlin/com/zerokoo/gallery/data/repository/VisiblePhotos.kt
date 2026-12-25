package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoDay
import com.zerokoo.gallery.data.model.PhotosByDay
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 볼 수 있는 모든 사진을 격자의 순서대로. 사진이 바뀌면 다시 읽고, 그때 하던 읽기는 버린다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun MediaStorePhotoSource.visiblePhotos(): Flow<List<MediaStoreSyncRow>> = revision.mapLatest { untilAnswered(::queryRowsForSync) }

/** 앞날의 사진은 줄을 세울 때 지금으로 보므로 오늘에 넣는다. 그대로 나누면 같은 날이 여러 번 나올 수 있다. */
internal fun List<GridPhoto>.byDay(
    zone: ZoneId,
    nowUtcMillis: Long,
): PhotosByDay {
    // 자정에 시계를 되돌리는 곳에서는 날이 바뀐 뒤에 앞 날이 다시 온다. 그래서 이어진 것끼리가 아니라 날짜로 모은다.
    val days = LinkedHashMap<Long?, MutableList<GridPhoto>>()
    var last: Long? = null
    var inLast: MutableList<GridPhoto>? = null
    for (photo in this) {
        val day = photo.dateTakenUtc?.let { zone.epochDayOf(minOf(it, nowUtcMillis)) }
        // 사진은 때의 순서로 온다. 앞 사진과 같은 날이면 표에서 다시 찾지 않는다.
        val inDay = inLast?.takeIf { day == last } ?: days.getOrPut(day) { ArrayList() }
        inDay += photo
        last = day
        inLast = inDay
    }
    return PhotosByDay(
        zone,
        today = LocalDate.ofEpochDay(zone.epochDayOf(nowUtcMillis)),
        days.map { (day, photos) -> PhotoDay(day?.let(LocalDate::ofEpochDay), photos) },
    )
}

/** 사진마다 부른다. `atZone` 을 거치면 버릴 객체가 넷 더 생긴다. */
private fun ZoneId.epochDayOf(utcMillis: Long): Long {
    val offset = rules.getOffset(Instant.ofEpochMilli(utcMillis))
    return Math.floorDiv(utcMillis + offset.totalSeconds * MILLIS_PER_SECOND, MILLIS_PER_DAY)
}

private const val MILLIS_PER_SECOND = 1_000L
private const val MILLIS_PER_DAY = 24 * 60 * 60 * MILLIS_PER_SECOND
