package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.filter
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class FavoritesViewModel
    @Inject
    constructor(
        photos: PhotoRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        /**
         * 아직 읽지 못했으면 null. 휴지통에 있거나 볼 수 없는 사진은 별이 남아 있어도 나오지 않는다.
         * 전체 화면에서 별을 풀고 돌아왔을 때 이미 빠져 있도록, 가려져 있는 동안에도 따라간다.
         */
        val state: StateFlow<GridUiState?> =
            combine(photos.photosByMonthFlow(), favorites.favoriteIdsFlow(), settings.densities) { all, ids, densities ->
                GridUiState(GridItems(all.filter { it.mediaStoreId in ids }), densities, favoriteIds = ids)
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }
    }
