package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepository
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

/** 앨범의 격자. [name] 은 앨범을 읽기 전과 없어진 뒤에 제목으로 쓴다. */
@Serializable
data class AlbumRoute(
    val kind: AlbumKind,
    val id: Long,
    val name: String?,
)

/** 내 앨범의 표지를 고르는 격자. */
@Serializable
data class CoverRoute(
    val albumId: Long,
)

/** [album] 이 null 이면 이제 없는 앨범이다. */
data class AlbumUiState(
    val album: Album?,
    val grid: GridUiState,
)

@HiltViewModel
class AlbumViewModel
    @Inject
    constructor(
        private val saved: SavedStateHandle,
        private val albums: AlbumRepository,
        favorites: FavoritesRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        val route: AlbumRoute get() = saved.toRoute()

        /** 아직 읽지 못했으면 null. 전체 화면에서 앨범에서 빼고 돌아왔을 때 이미 빠져 있도록, 가려져 있는 동안에도 따라간다. */
        val state: StateFlow<AlbumUiState?> =
            combine(
                route.run { albums.photosFlow(AlbumKey(kind, id)) },
                settings.densities,
                favorites.favoriteIdsFlow(),
            ) { (album, photos), densities, favoriteIds ->
                AlbumUiState(album, GridUiState(GridItems(photos), densities, favoriteIds = favoriteIds))
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.Eagerly, initialValue = null)

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }

        /** 경로의 이름도 바꾼다. 지운 뒤나 되살아난 직후에 옛 이름이 보이지 않는다. */
        fun rename(name: String) {
            saved[AlbumRoute::name.name] = name
            viewModelScope.launch { albums.renameAlbum(route.id, name) }
        }

        fun remove(photoIds: Set<Long>) {
            viewModelScope.launch { albums.removeFromAlbum(route.id, photoIds.toList()) }
        }

        fun delete() {
            viewModelScope.launch { albums.deleteAlbum(route.id) }
        }
    }

@HiltViewModel
class CoverViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val albums: AlbumRepository,
        private val settings: GridSettingsRepository,
    ) : ViewModel() {
        private val albumId = saved.toRoute<CoverRoute>().albumId

        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<AlbumUiState?> =
            combine(albums.photosFlow(AlbumKey(AlbumKind.Manual, albumId)), settings.densities) { (album, photos), densities ->
                AlbumUiState(album, GridUiState(GridItems(photos), densities))
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        fun choose(
            width: ScreenWidth,
            density: Density,
        ) {
            viewModelScope.launch { settings.setDensity(width, density) }
        }

        /** null 이면 저절로 정해지는 표지로 돌아간다. 화면을 떠나면 쓰던 것이 취소되므로 [onSaved] 를 받은 뒤에 떠난다. */
        fun setCover(
            photoId: Long?,
            onSaved: () -> Unit,
        ) {
            viewModelScope.launch {
                albums.setCustomCover(albumId, photoId)
                onSaved()
            }
        }
    }
