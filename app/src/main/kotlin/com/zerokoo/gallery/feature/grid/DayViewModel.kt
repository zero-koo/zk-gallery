package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import java.time.LocalDate
import javax.inject.Inject

/** 그날의 격자. [day] 는 「2026-01-14」이고, null 이면 「날짜 모름」이다. */
@Serializable
data class DayRoute(
    val day: String?,
)

@HiltViewModel
class DayViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        calendar: CalendarRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        val date: LocalDate? = saved.toRoute<DayRoute>().day?.let(LocalDate::parse)

        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<GridUiState?> =
            combine(
                calendar.photosFlow(date).map { GridItems(it, hasHeaders = false) },
                settings.densities,
                favorites.favoriteIdsFlow(),
            ) { items, densities, favoriteIds -> GridUiState(items, densities, favoriteIds = favoriteIds) }
                .flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }
    }
