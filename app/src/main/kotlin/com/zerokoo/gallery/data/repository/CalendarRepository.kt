package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.model.PhotosByMonth
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.YearMonth

/** 색인의 사진을 날짜로 본다. 날짜는 기기의 시간대로 나누고, 시간대가 바뀌면 다시 나눠 보낸다. */
interface CalendarRepository {
    fun todayFlow(): Flow<LocalDate>

    /**
     * 달력에 놓을 달. 최근 것부터 가장 오래된 사진의 달까지 빠짐없이 있다.
     * 앞날의 달은 사진이 있는 것만 있다. 시계가 틀린 사진 한 장 때문에 빈 달 수백 개가 맨 위에 놓이지 않게 한다.
     */
    fun monthsFlow(): Flow<List<YearMonth>>

    /** 사진이 있는 날만 있다. */
    fun daysFlow(month: YearMonth): Flow<Map<LocalDate, DayBucket>>

    /** 「날짜 모름」. 사진이 없으면 null. */
    fun dateUnknownFlow(): Flow<DayBucket?>

    /** 그날의 격자에 놓을 사진. [date] 가 null 이면 「날짜 모름」이다. */
    fun photosFlow(date: LocalDate?): Flow<PhotosByMonth>
}
