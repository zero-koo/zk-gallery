package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.model.TagContents
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.model.filter
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import javax.inject.Inject

/** 태그의 격자. [name] 은 태그를 읽기 전에 제목으로 쓴다. */
@Serializable
data class TagRoute(
    val id: Long,
    val name: String,
)

/** [tag] 가 null 이면 이제 없는 태그다. */
data class TagUiState(
    val tag: TagContents?,
    val grid: GridUiState,
)

@HiltViewModel
class TagViewModel
    @Inject
    constructor(
        private val saved: SavedStateHandle,
        private val tags: TagRepository,
        photos: PhotoRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        val route: TagRoute = saved.toRoute()

        /** 아직 읽지 못했으면 null. 전체 화면에서 태그를 떼고 돌아왔을 때 이미 빠져 있도록, 가려져 있는 동안에도 따라간다. */
        val state: StateFlow<TagUiState?> =
            combine(
                photos.photosByDayFlow(),
                tags.contentsFlow(route.id),
                settings.densities,
                favorites.favoriteIdsFlow(),
            ) { all, tag, densities, favoriteIds ->
                val tagged = all.filter { it.mediaStoreId in tag?.photoIds.orEmpty() }
                TagUiState(tag, GridUiState(GridItems(tagged), densities, favoriteIds = favoriteIds))
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }

        /** 경로의 이름도 바꾼다. 되살아난 직후에 옛 이름이 보이지 않는다. */
        fun rename(to: TagPath) {
            saved[TagRoute::name.name] = to.text
            viewModelScope.launch { tags.rename(route.id, to) }
        }

        fun delete() {
            viewModelScope.launch { tags.delete(route.id) }
        }
    }
