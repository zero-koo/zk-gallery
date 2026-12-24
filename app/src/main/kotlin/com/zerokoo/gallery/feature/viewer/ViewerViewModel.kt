package com.zerokoo.gallery.feature.viewer

import android.content.IntentSender
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import java.time.ZoneId
import javax.inject.Inject

@Serializable
data class ViewerRoute(val photoId: Long)

data class ViewerUiState(val pages: ViewerPages, val favoriteIds: Set<Long> = emptySet())

@HiltViewModel
class ViewerViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val photos: PhotoRepository,
    private val favorites: FavoritesRepository,
    val decoder: PhotoDecoder,
) : ViewModel() {

    /** 경로가 준 값을 덮어쓴다. 앱이 끝났다 되살아나도 마지막에 보던 사진이 나온다. */
    private val currentId = saved.getMutableStateFlow(ViewerRoute::photoId.name, 0L)

    /** 휴지통으로 보낼지 시스템이 묻고 있는 사진. 답은 앱이 되살아난 뒤에 올 수도 있다. */
    private val askingId = saved.getMutableStateFlow<Long?>("askingId", null)

    /** [askingId] 를 보내면 볼 사진. 되살아난 뒤에는 순서에서 그 사진이 있던 곳을 알 수 없어 물을 때 적어 둔다. */
    private val nextId = saved.getMutableStateFlow<Long?>("nextId", null)

    /** 휴지통으로 보낸 사진. MediaStore 의 변화가 목록에 닿기를 기다리지 않고 뺀다. [askingId] 를 비우기 전에 바꾼다. */
    private val trashedIds = MutableStateFlow(emptySet<Long>())

    @Volatile private var last: ViewerPages? = null

    /** 아직 읽지 못했으면 null. */
    val state: StateFlow<ViewerUiState?> = combine(pages(), favorites.favoriteIdsFlow(), ::ViewerUiState)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

    /** 사진이 많으면 순서를 읽는 데 오래 걸리므로 누른 사진부터 준다. */
    private fun pages(): Flow<ViewerPages> = flow {
        if (last == null) {
            photos.getById(currentId.value)?.let { photo ->
                val opened = GridPhoto(photo.mediaStoreId, photo.dateTakenUtc, photo.dateModifiedUtc)
                emit(ViewerPages.of(ZoneId.systemDefault(), listOf(opened), opened.mediaStoreId, old = null))
            }
        }
        combine(photos.photosByMonthFlow(), askingId, trashedIds) { byMonth, asking, _ -> byMonth to asking }.collect { (byMonth, asking) ->
            // 묻는 동안 사진이 없어지면 여기서 보낸 것인지 다른 앱이 지운 것인지 답을 받아야 안다.
            if (asking != null) return@collect
            val seen = currentId.value
            // 함께 온 값은 askingId 보다 늦을 수 있다.
            val trashed = trashedIds.value
            val left = byMonth.months.flatMap { month -> month.photos.filter { it.mediaStoreId !in trashed } }
            val pages = if (left.isEmpty() && seen in trashed) {
                ViewerPages(byMonth.zone, emptyList(), current = 0)
            } else {
                ViewerPages.of(byMonth.zone, left, if (seen in trashed) left.first().mediaStoreId else seen, last)
            }
            last = pages
            emit(pages)
        }
    }

    fun onShow(photoId: Long) {
        currentId.value = photoId
    }

    /** 그 사이에 없어졌으면 null. */
    suspend fun details(photoId: Long): Photo? = photos.getById(photoId)

    fun setFavorite(photoId: Long, isFavorite: Boolean) {
        viewModelScope.launch { if (isFavorite) favorites.add(photoId) else favorites.remove(photoId) }
    }

    /** 시스템이 사용자에게 물을 요청. 답은 [onTrashAnswer] 로 받는다. 이미 묻고 있으면 null. 새 요청은 앞의 요청을 취소한다. */
    suspend fun askToTrash(photoId: Long): IntentSender? {
        if (!askingId.compareAndSet(null, photoId)) return null
        nextId.value = last?.pages?.let { pages ->
            val place = pages.indexOfFirst { it.id == photoId }
            pages.getOrNull(place + 1) ?: pages.getOrNull(place - 1)
        }?.id
        return try {
            withContext(Dispatchers.IO) { photos.buildTrashRequest(listOf(photoId)) }
        } catch (e: Exception) {
            // 창이 뜨기 전에 화면이 다시 만들어지면 답이 오지 않는다.
            askingId.value = null
            throw e
        }
    }

    fun onTrashAnswer(allowed: Boolean) {
        val id = askingId.value ?: return
        if (allowed) {
            trashedIds.value += id
            nextId.value?.let { currentId.value = it }
        }
        askingId.value = null
    }
}
