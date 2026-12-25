package com.zerokoo.gallery.feature.albums

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.repository.AlbumRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.Serializable
import javax.inject.Inject

/** 앨범에 넣는 일이 어디까지 갔는지. [Added.count] 는 새로 들어간 장수다. 이미 있던 사진은 세지 않는다. */
sealed interface Adding {
    data object Choosing : Adding

    data object Saving : Adding

    data class Added(
        val name: String,
        val count: Int,
    ) : Adding,
        Serializable {
        private companion object {
            const val serialVersionUID = 1L
        }
    }
}

/** 판을 열 때마다 하나씩 있다. 저장하거나 닫히는 사이에 고른 사진이 모두 사라져도 다음 판이 지난 결과를 물려받지 않는다. */
@HiltViewModel
class AddToAlbumViewModel
    @Inject
    constructor(
        private val saved: SavedStateHandle,
        private val repository: AlbumRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val albums: StateFlow<List<Album>?> =
            repository
                .albumsFlow()
                .map { albums -> albums.filter { it.key.kind == AlbumKind.Manual } }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        /** 넣는 사이에 화면이 다시 만들어져도 넣은 것을 알릴 수 있게 여기에 둔다. 넣은 결과는 앱이 끝났다 되살아나도 남는다. */
        private val _adding = MutableStateFlow<Adding>(saved.get<Adding.Added>(ADDED) ?: Adding.Choosing)
        val adding: StateFlow<Adding> = _adding.asStateFlow()

        fun add(
            album: Album,
            photoIds: Set<Long>,
        ) = save(album.name.orEmpty(), photoIds) { album.key.id }

        fun addToNew(
            name: String,
            photoIds: Set<Long>,
        ) = save(name, photoIds) { repository.createAlbum(name) }

        /** 판이 닫히는 사이에 또 누르면 다른 앨범에도 들어가므로 한 번만 넣는다. */
        private fun save(
            name: String,
            photoIds: Set<Long>,
            albumId: suspend () -> Long,
        ) {
            if (!_adding.compareAndSet(Adding.Choosing, Adding.Saving)) return
            viewModelScope.launch {
                val added = Adding.Added(name, repository.addToAlbum(albumId(), photoIds.toList()))
                saved[ADDED] = added
                _adding.value = added
            }
        }

        private companion object {
            const val ADDED = "added"
        }
    }
