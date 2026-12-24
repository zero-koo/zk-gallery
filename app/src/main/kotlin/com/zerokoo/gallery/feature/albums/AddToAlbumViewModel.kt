package com.zerokoo.gallery.feature.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.repository.AlbumRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class AddToAlbumViewModel @Inject constructor(private val repository: AlbumRepository) : ViewModel() {

    /** 아직 읽지 못했으면 null. */
    val albums: StateFlow<List<Album>?> = repository.albumsFlow()
        .map { albums -> albums.filter { it.key.kind == AlbumKind.Manual } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

    /** [onAdded] 는 새로 들어간 장수를 받는다. 이미 있던 사진은 세지 않는다. */
    fun add(albumId: Long, photoIds: Set<Long>, onAdded: (count: Int) -> Unit) {
        viewModelScope.launch { onAdded(repository.addToAlbum(albumId, photoIds.toList())) }
    }

    fun addToNew(name: String, photoIds: Set<Long>, onAdded: (count: Int) -> Unit) {
        viewModelScope.launch { onAdded(repository.addToAlbum(repository.createAlbum(name), photoIds.toList())) }
    }
}
