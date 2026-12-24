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
import java.time.YearMonth
import java.time.ZoneId

/** 볼 수 있는 모든 사진을 격자의 순서대로. 사진이 바뀌면 다시 읽고, 그때 하던 읽기는 버린다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun MediaStorePhotoSource.visiblePhotos(): Flow<List<MediaStoreSyncRow>> = revision.mapLatest { untilAnswered(::queryRowsForSync) }

internal fun MediaStoreSyncRow.toGridPhoto() = GridPhoto(mediaStoreId, dateTakenUtc, dateModifiedUtc)

/** 앞날의 사진은 줄을 세울 때 지금으로 보므로 이번 달에 넣는다. 그대로 나누면 같은 달이 여러 번 나올 수 있다. */
internal fun List<GridPhoto>.byMonth(zone: ZoneId, nowUtcMillis: Long): PhotosByMonth {
    val months = groupBy { photo ->
        photo.dateTakenUtc?.let { YearMonth.from(Instant.ofEpochMilli(minOf(it, nowUtcMillis)).atZone(zone)) }
    }
    return PhotosByMonth(zone, months.map { (month, photos) -> PhotoMonth(month, photos) })
}
