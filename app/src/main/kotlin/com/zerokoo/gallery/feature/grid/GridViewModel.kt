package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.image.ThumbnailCache
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/** [indexPercent] 는 첫 색인을 만드는 동안에만 있다. [expiresUtc] 는 휴지통의 사진이 완전히 지워질 때다. */
data class GridUiState(
    val items: GridItems,
    val density: Density = Density.Three,
    val indexPercent: Int? = null,
    val favoriteIds: Set<Long> = emptySet(),
    val expiresUtc: Map<Long, Long> = emptyMap(),
)

@HiltViewModel
class GridViewModel @Inject constructor(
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
            settings.density,
            longEnoughToTell(index.firstIndexPercent),
            favorites.favoriteIdsFlow(),
            ::GridUiState,
        )
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

    val thumbnailWriteFailure: Flow<Unit> = thumbnails.writeFailure

    init {
        viewModelScope.launch { index.startFirstIndex() }
    }

    fun choose(density: Density) {
        viewModelScope.launch { settings.setDensity(density) }
    }
}

/** 사진이 적으면 색인이 금방 끝난다. 그때도 알림줄을 보이면 격자가 한 번 덜컥인다. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun longEnoughToTell(percent: Flow<Int?>): Flow<Int?> =
    percent.map { it != null }.distinctUntilChanged().transformLatest { indexing ->
        emit(null)
        if (indexing) {
            delay(500L)
            emitAll(percent)
        }
    }.distinctUntilChanged()
