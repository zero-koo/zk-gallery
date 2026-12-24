package com.zerokoo.gallery.feature.grid

import androidx.lifecycle.ViewModel
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

@HiltViewModel
class GridViewModel @Inject constructor(photos: PhotoRepository) : ViewModel() {
    val visibleCount: Flow<Int> = photos.visibleCountFlow()
}
