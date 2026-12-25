package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.PlaceRepository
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
import javax.inject.Inject

/** 지도에서 고른 묶음의 격자. [photoId] 와 [level] 은 [PlaceKey] 의 것이다. */
@Serializable
data class PlaceRoute(
    val photoId: Long,
    val level: Int,
) {
    constructor(key: PlaceKey) : this(key.photoId, key.level)

    val key: PlaceKey get() = PlaceKey(photoId, level)
}

@HiltViewModel
class PlaceViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        places: PlaceRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<GridUiState?> =
            combine(
                places.photosFlow(saved.toRoute<PlaceRoute>().key).map { GridItems(it) },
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
