package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.core.common.longEnoughToTell
import com.zerokoo.gallery.core.image.ThumbnailCache
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [indexPercent] 는 첫 색인을 만드는 동안에만 있다. [expiresUtc] 는 휴지통의 사진이 완전히 지워질 때다. */
data class GridUiState(
    val items: GridItems,
    val densities: Densities = Densities(),
    val indexPercent: Int? = null,
    val favoriteIds: Set<Long> = emptySet(),
    val expiresUtc: Map<Long, Long> = emptyMap(),
)

@HiltViewModel
class GridViewModel
    @Inject
    constructor(
        photos: PhotoRepository,
        index: IndexRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
        thumbnails: ThumbnailCache,
    ) : ViewModel() {
        /**
         * 아직 읽지 못했으면 null. 보는 화면이 다시 나타나면 다시 읽는다. 그때 화면이 떠날 때의 목록을 먼저 주므로,
         * 화면은 남겨 둔 자리를 그 목록에서 찾은 뒤 새 목록으로 옮길 수 있다.
         */
        val state: StateFlow<GridUiState?> =
            combine(
                photos.photosByMonthFlow().map(::GridItems),
                settings.densities,
                longEnoughToTell(index.firstIndexPercent),
                favorites.favoriteIdsFlow(),
                ::GridUiState,
            ).flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        val thumbnailWriteFailure: Flow<Unit> = thumbnails.writeFailure

        init {
            viewModelScope.launch { index.startFirstIndex() }
        }

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }
    }
