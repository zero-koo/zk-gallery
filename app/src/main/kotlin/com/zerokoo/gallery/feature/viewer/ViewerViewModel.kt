package com.zerokoo.gallery.feature.viewer

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import java.time.ZoneId
import javax.inject.Inject

@Serializable
data class ViewerRoute(val photoId: Long)

@HiltViewModel
class ViewerViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val photos: PhotoRepository,
    val decoder: PhotoDecoder,
) : ViewModel() {

    /** 경로가 준 값을 덮어쓴다. 앱이 끝났다 되살아나도 마지막에 보던 사진이 나온다. */
    private val currentId = saved.getMutableStateFlow(ViewerRoute::photoId.name, 0L)

    private var last: ViewerPages? = null

    /** 아직 읽지 못했으면 null. 사진이 많으면 순서를 읽는 데 오래 걸리므로 누른 사진부터 준다. */
    val pages: StateFlow<ViewerPages?> = flow {
        if (last == null) {
            photos.getById(currentId.value)?.let { photo ->
                val opened = GridPhoto(photo.mediaStoreId, photo.dateTakenUtc, photo.dateModifiedUtc)
                emit(ViewerPages.of(ZoneId.systemDefault(), listOf(opened), currentId.value, old = null))
            }
        }
        photos.photosByMonthFlow().collect { byMonth ->
            val pages = ViewerPages.of(byMonth.zone, byMonth.months.flatMap { it.photos }, currentId.value, last)
            last = pages
            emit(pages)
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

    fun onShow(photoId: Long) {
        currentId.value = photoId
    }
}
