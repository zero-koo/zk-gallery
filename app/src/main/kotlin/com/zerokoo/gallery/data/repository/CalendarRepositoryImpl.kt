package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotoDay
import com.zerokoo.gallery.data.model.PhotosByDay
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

/** [dateChanges] 는 처음에 한 번, 그리고 오늘이 바뀔 때마다 온다. [hidden] 은 색인에 아직 있어도 셈에서 뺄 사진이다. */
class CalendarRepositoryImpl(
    private val photoIndexDao: PhotoIndexDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    private val dateChanges: Flow<Unit>,
    private val hidden: Flow<Set<Long>>,
) : CalendarRepository {
    /** 시간대와 그곳의 오늘. 둘을 따로 흘리면 바뀌는 사이에 새 시간대와 옛 오늘이 짝지어진다. */
    private val local = combine(zones, dateChanges) { zone, _ -> zone to time.nowInstant().atZone(zone).toLocalDate() }

    override fun todayFlow(): Flow<LocalDate> = local.map { (_, today) -> today }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun monthsFlow(): Flow<List<YearMonth>> =
        local
            .map { (zone, today) -> zone to YearMonth.from(today) }
            .distinctUntilChanged()
            .flatMapLatest { (zone, thisMonth) -> monthsFlow(zone, thisMonth) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private fun monthsFlow(
        zone: ZoneId,
        thisMonth: YearMonth,
    ): Flow<List<YearMonth>> {
        val ahead = photoIndexDao.takenBetween(thisMonth.plusMonths(1).atDay(1).startIn(zone), Long.MAX_VALUE).withoutHidden()
        return combine(ahead, photoIndexDao.oldestTaken()) { photos, oldest ->
            val last = oldest?.let { YearMonth.from(it.dateIn(zone)) } ?: thisMonth
            photos.map { YearMonth.from(it.takenDateIn(zone)) }.distinct() +
                thisMonth +
                generateSequence(thisMonth.minusMonths(1)) { it.minusMonths(1) }.takeWhile { it >= last }
        }
    }

    /** 하루의 길이는 시간대와 서머타임에 따라 다르므로 SQL 이 아니라 여기서 날짜를 나눈다. */
    override fun daysFlow(month: YearMonth): Flow<Map<LocalDate, DayBucket>> =
        inZone { zone ->
            takenIn(month.atDay(1), month.atEndOfMonth(), zone).withoutHidden().map { newestFirst ->
                newestFirst.groupBy { it.takenDateIn(zone) }.mapValues { (_, photos) -> photos.toBucket() }
            }
        }

    override fun dateUnknownFlow(): Flow<DayBucket?> =
        photoIndexDao
            .dateUnknown()
            .withoutHidden()
            .map { it.ifEmpty { null }?.toBucket() }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    override fun photosFlow(date: LocalDate?): Flow<PhotosByDay> =
        inZone { zone ->
            val photos = if (date == null) photoIndexDao.dateUnknown() else takenIn(date, date, zone)
            photos.map { newestFirst ->
                val today = time.nowInstant().atZone(zone).toLocalDate()
                PhotosByDay(zone, today, if (newestFirst.isEmpty()) emptyList() else listOf(PhotoDay(date, newestFirst)))
            }
        }

    /** 서머타임이 자정을 막 지나 끝나면 어제의 끝이 한 번 더 온다. 넉넉히 읽고 날짜로 거른다. */
    private fun takenIn(
        first: LocalDate,
        last: LocalDate,
        zone: ZoneId,
    ): Flow<List<GridPhoto>> =
        photoIndexDao
            .takenBetween(first.startIn(zone), last.plusDays(1).startIn(zone) + REPEATED_MILLIS)
            .map { photos -> photos.filter { it.takenDateIn(zone) in first..last } }

    /** 그날의 격자와 전체 화면은 스스로 가리므로 달력에만 쓴다. */
    private fun Flow<List<GridPhoto>>.withoutHidden(): Flow<List<GridPhoto>> =
        combine(hidden) { photos, hidden -> photos.filterNot { it.mediaStoreId in hidden } }

    /** Room 은 색인의 어느 줄이 바뀌어도 다시 읽어 보내므로, 결과가 그대로면 거른다. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T> inZone(read: (ZoneId) -> Flow<T>): Flow<T> =
        zones.flatMapLatest(read).distinctUntilChanged().flowOn(Dispatchers.Default)

    private fun List<GridPhoto>.toBucket() = DayBucket(size, cover = first())

    private fun LocalDate.startIn(zone: ZoneId): Long = atStartOfDay(zone).toInstant().toEpochMilli()

    private fun Long.dateIn(zone: ZoneId): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

    /** 찍은 때로 찾은 사진에만 쓴다. */
    private fun GridPhoto.takenDateIn(zone: ZoneId): LocalDate = checkNotNull(dateTakenUtc).dateIn(zone)

    private companion object {
        const val REPEATED_MILLIS = 3 * 60 * 60 * 1_000L
    }
}
