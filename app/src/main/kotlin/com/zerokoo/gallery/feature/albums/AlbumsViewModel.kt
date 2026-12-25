package com.zerokoo.gallery.feature.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.repository.AlbumRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AlbumsViewModel
    @Inject
    constructor(
        private val repository: AlbumRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val albums: StateFlow<List<Album>?> =
            repository.albumsFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        /** [onCreated] 는 만든 앨범의 id 를 받는다. */
        fun create(
            name: String,
            onCreated: (id: Long) -> Unit,
        ) {
            viewModelScope.launch { onCreated(repository.createAlbum(name)) }
        }
    }
