package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class CalendarRepositoryImpl(
    private val photoIndexDao: PhotoIndexDao,
    private val zones: Flow<ZoneId>,
) : CalendarRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun dailyBucketsForMonth(month: YearMonth): Flow<List<DayBucket>> = zones.flatMapLatest { zone -> bucketsIn(month, zone) }

    private fun bucketsIn(month: YearMonth, zone: ZoneId): Flow<List<DayBucket>> {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endExclusive = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return photoIndexDao.dailyBucketsForMonth(start, endExclusive).map { rows ->
            rows.map { row ->
                DayBucket(
                    date = Instant.ofEpochMilli(row.dateUtcMillis).atZone(zone).toLocalDate(),
                    count = row.count,
                    coverPhotoId = row.coverMediaStoreId,
                )
            }
        }
    }

    override fun dateUnknownCountFlow(): Flow<Int> = photoIndexDao.dateUnknownCount()
}
