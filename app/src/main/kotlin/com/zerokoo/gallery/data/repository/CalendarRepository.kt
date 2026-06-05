package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth
import java.time.ZoneId

interface CalendarRepository {
    fun dailyBucketsForMonth(month: YearMonth, zone: ZoneId): Flow<List<DayBucket>>
    fun dateUnknownCountFlow(): Flow<Int>
}
