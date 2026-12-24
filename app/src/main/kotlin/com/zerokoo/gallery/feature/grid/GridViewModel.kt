package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class GridViewModel @Inject constructor(photos: PhotoRepository) : ViewModel() {
    /** 아직 세지 못했으면 null. 보는 화면이 다시 나타나면 다시 센다. */
    val visibleCount: StateFlow<Int?> = photos.visibleCountFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)
}
