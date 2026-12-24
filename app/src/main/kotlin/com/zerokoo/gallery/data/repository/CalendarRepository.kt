package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

interface CalendarRepository {
    /** 날짜는 기기의 시간대로 나눈다. 시간대가 바뀌면 다시 나눠 보낸다. */
    fun dailyBucketsForMonth(month: YearMonth): Flow<List<DayBucket>>
    fun dateUnknownCountFlow(): Flow<Int>
}
