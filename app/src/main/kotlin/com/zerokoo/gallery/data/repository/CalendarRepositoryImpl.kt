package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class CalendarRepositoryImpl(
    private val photoIndexDao: PhotoIndexDao,
    private val zones: Flow<ZoneId>,
) : CalendarRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun dailyBucketsForMonth(month: YearMonth): Flow<List<DayBucket>> =
        zones.flatMapLatest { zone -> dailyBuckets(month, zone) }.flowOn(Dispatchers.Default)

    /** 하루의 길이는 시간대와 서머타임에 따라 다르므로 SQL 이 아니라 여기서 날짜를 나눈다. */
    private fun dailyBuckets(month: YearMonth, zone: ZoneId): Flow<List<DayBucket>> {
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val endExclusive = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return photoIndexDao.takenBetween(start, endExclusive).map { newestFirst ->
            newestFirst
                .groupBy { Instant.ofEpochMilli(it.dateTakenUtc).atZone(zone).toLocalDate() }
                .map { (date, photos) -> DayBucket(date, photos.size, coverPhotoId = photos.first().mediaStoreId) }
                .sortedBy { it.date }
        }
    }

    override fun dateUnknownCountFlow(): Flow<Int> = photoIndexDao.dateUnknownCount()
}
