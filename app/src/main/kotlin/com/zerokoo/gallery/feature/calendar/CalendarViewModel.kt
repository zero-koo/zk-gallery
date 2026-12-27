package com.zerokoo.gallery.feature.calendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.longEnoughToTell
import com.zerokoo.gallery.data.model.DayBucket
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

/** 첫 색인을 만드는 중이다. [percentToTell] 은 알릴 만큼 길어진 뒤에만 있다. */
data class Indexing(
    val percentToTell: Int?,
)

/** [unknown] 은 「날짜 모름」이다. 사진이 없으면 null. [indexing] 은 첫 색인을 만드는 동안에만 있다. */
data class CalendarUiState(
    val today: LocalDate,
    val months: List<YearMonth>,
    val unknown: DayBucket?,
    val indexing: Indexing?,
)

@HiltViewModel
class CalendarViewModel
    @Inject
    constructor(
        private val calendar: CalendarRepository,
        index: IndexRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<CalendarUiState?> =
            combine(
                calendar.todayFlow(),
                calendar.monthsFlow(),
                calendar.dateUnknownFlow(),
                index.firstIndexPercent.map { it != null }.distinctUntilChanged(),
                longEnoughToTell(index.firstIndexPercent),
            ) { today, months, unknown, isIndexing, percent ->
                CalendarUiState(today, months, unknown, if (isIndexing) Indexing(percent) else null)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        private val days = HashMap<YearMonth, StateFlow<Map<LocalDate, DayBucket>?>>()

        /** 보이는 동안만 읽는다. 한 번 읽은 달은 남겨 두어, 되돌아올 때 칸이 비었다 차지 않게 한다. 아직 읽지 못했으면 null. */
        fun daysIn(month: YearMonth): StateFlow<Map<LocalDate, DayBucket>?> =
            days.getOrPut(month) {
                calendar.daysFlow(month).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)
            }
    }
