package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoMonth
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

class CalendarRepositoryImpl(
    private val photoIndexDao: PhotoIndexDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
) : CalendarRepository {

    override fun monthsFlow(): Flow<List<YearMonth>> = inZone { zone ->
        val thisMonth = YearMonth.from(time.nowInstant().atZone(zone))
        val ahead = photoIndexDao.takenBetween(thisMonth.plusMonths(1).atDay(1).startIn(zone), Long.MAX_VALUE)
        combine(ahead, photoIndexDao.oldestTaken()) { photos, oldest ->
            val last = oldest?.let { YearMonth.from(it.dateIn(zone)) } ?: thisMonth
            photos.map { YearMonth.from(it.takenDateIn(zone)) }.distinct() +
                thisMonth +
                generateSequence(thisMonth.minusMonths(1)) { it.minusMonths(1) }.takeWhile { it >= last }
        }
    }

    /** 하루의 길이는 시간대와 서머타임에 따라 다르므로 SQL 이 아니라 여기서 날짜를 나눈다. */
    override fun daysFlow(month: YearMonth): Flow<Map<LocalDate, DayBucket>> = inZone { zone ->
        takenIn(month.atDay(1), month.atEndOfMonth(), zone).map { newestFirst ->
            newestFirst.groupBy { it.takenDateIn(zone) }.mapValues { (_, photos) -> photos.toBucket() }
        }
    }

    override fun dateUnknownFlow(): Flow<DayBucket?> =
        photoIndexDao.dateUnknown().map { it.ifEmpty { null }?.toBucket() }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override fun photosFlow(date: LocalDate?): Flow<PhotosByMonth> = inZone { zone ->
        val photos = if (date == null) photoIndexDao.dateUnknown() else takenIn(date, date, zone)
        photos.map { newestFirst ->
            PhotosByMonth(zone, if (newestFirst.isEmpty()) emptyList() else listOf(PhotoMonth(date?.let(YearMonth::from), newestFirst)))
        }
    }

    /** 서머타임이 자정을 막 지나 끝나면 어제의 끝이 한 번 더 온다. 넉넉히 읽고 날짜로 거른다. */
    private fun takenIn(first: LocalDate, last: LocalDate, zone: ZoneId): Flow<List<GridPhoto>> =
        photoIndexDao.takenBetween(first.startIn(zone), last.plusDays(1).startIn(zone) + REPEATED_MILLIS)
            .map { photos -> photos.filter { it.takenDateIn(zone) in first..last } }

    /** Room 은 색인의 어느 줄이 바뀌어도 다시 읽어 보내므로, 결과가 그대로면 거른다. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> inZone(read: (ZoneId) -> Flow<T>): Flow<T> =
        zones.flatMapLatest(read).distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun List<GridPhoto>.toBucket() = DayBucket(size, cover = first())

    private fun LocalDate.startIn(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private fun Long.dateIn(zone: ZoneId): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

    /** 찍은 때로 찾은 사진에만 쓴다. */
    private fun GridPhoto.takenDateIn(zone: ZoneId): LocalDate = dateTakenUtc!!.dateIn(zone)

    private companion object {
        const val REPEATED_MILLIS = 3 * 60 * 60 * 1_000L
    }
}
