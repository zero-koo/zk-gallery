package com.zerokoo.gallery.feature.grid

import android.content.IntentSender
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.repository.AndroidPhotoMutations.Companion.MAX_URIS_PER_REQUEST
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.Serializable
import javax.inject.Inject

/** 맞추기는 변화를 2초 기다렸다 시작하고, 사진이 많으면 몇 초 걸린다. */
private const val HIDDEN_MILLIS = 10_000L

/** 시스템이 사용자에게 묻고 나서 하는 일. */
enum class SystemChange { Trash, DeletePermanently }

sealed interface SelectionEvent {
    /** [SelectionViewModel.onAsk] 가 참이면 창을 띄운다. 답은 [SelectionViewModel.onAnswer] 로 받는다. */
    data class Ask(val request: IntentSender) : SelectionEvent

    /** 사용자가 허락하지 않았다. 앞의 [done] 장은 이미 끝났고 [left] 장은 그대로 있다. */
    data class Refused(val change: SystemChange, val done: Int, val left: Int) : SelectionEvent
}

/**
 * [ids] 가 비어 있으면 고르는 중이 아니다. 그 사이에 없어진 사진도 들어 있다.
 * [gone] 은 방금 보내거나 지운 사진이다. 그날의 격자는 색인이 맞춰지는 몇 초 뒤에야 목록에서 빠지므로 그동안 가린다.
 */
data class SelectionState(val ids: Set<Long>, val gone: Set<Long> = emptySet())

/** 고른 사진과, 고른 사진으로 하는 일. 격자가 있는 화면마다 하나씩 있고, 화면을 돌리거나 앱이 끝났다 되살아나도 남는다. */
@HiltViewModel
class SelectionViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val photos: PhotoRepository,
    private val favorites: FavoritesRepository,
) : ViewModel() {

    private val selected = saved.getMutableStateFlow("selectedIds", LongArray(0))

    /** 시스템이 묻고 있는 일. 그동안 [selected] 는 바뀌지 않고, 그 앞의 [MAX_URIS_PER_REQUEST] 장을 묻고 있다. 답은 앱이 되살아난 뒤에 올 수도 있다. */
    private val asking = saved.getMutableStateFlow<Asking?>("asking", null)

    private val toScreen = Channel<SelectionEvent>(Channel.BUFFERED)
    val events: Flow<SelectionEvent> = toScreen.receiveAsFlow()
    private var requesting: Job? = null

    private val gone = MutableStateFlow(emptySet<Long>())

    val state: StateFlow<SelectionState> = combine(selected, gone) { selected, gone -> SelectionState(selected.toSet(), gone) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, SelectionState(selected.value.toSet()))

    fun select(ids: Set<Long>) {
        if (asking.value == null) selected.value = ids.toLongArray()
    }

    init {
        // 창을 띄우기 전에 앱이 끝났으면 답이 오지 않는다. 다시 묻는다.
        asking.value?.let { if (!it.launched) request(it.change) }
    }

    /** 나눠 묻는 사이에 끝내도 이미 끝난 것은 알린다. */
    fun end() {
        requesting?.cancel()
        asking.value?.let { if (it.done > 0) refuse(it) }
        asking.value = null
        selected.value = LongArray(0)
    }

    suspend fun mimeType(photoId: Long): String? = photos.getById(photoId)?.mimeType

    fun setFavorite(ids: Set<Long>, isFavorite: Boolean) {
        viewModelScope.launch { if (isFavorite) favorites.addAll(ids) else favorites.removeAll(ids) }
    }

    /** 한 요청에 다 담지 못하면 허락을 받을 때마다 다음을 묻는다. 새 요청은 앞의 요청을 취소하므로 이미 묻고 있으면 아무것도 하지 않는다. */
    fun ask(change: SystemChange, ids: Set<Long>) {
        if (ids.isEmpty() || !asking.compareAndSet(null, Asking(change, done = 0))) return
        selected.value = ids.toLongArray()
        request(change)
    }

    /** 창을 띄우기 바로 전에 부른다. 그 사이에 고르기를 끝냈으면 거짓이다. */
    fun onAsk(): Boolean {
        asking.value = asking.value?.copy(launched = true) ?: return false
        return true
    }

    fun onAnswer(allowed: Boolean) {
        val answered = asking.value ?: return
        val (change, done) = answered
        if (!allowed) {
            asking.value = null
            refuse(answered)
            return
        }
        val asked = batch()
        selected.value = selected.value.drop(asked.size).toLongArray()
        hide(asked)
        if (selected.value.isEmpty()) {
            asking.value = null
        } else {
            asking.value = Asking(change, done + asked.size)
            request(change)
        }
    }

    private fun refuse(asking: Asking) {
        toScreen.trySend(SelectionEvent.Refused(asking.change, asking.done, left = selected.value.size))
    }

    private fun batch(): List<Long> = selected.value.take(MAX_URIS_PER_REQUEST)

    /** 되돌린 사진은 다시 보여야 하므로 오래 가리지 않는다. */
    private fun hide(ids: List<Long>) {
        gone.update { it + ids }
        viewModelScope.launch {
            delay(HIDDEN_MILLIS)
            gone.update { it - ids.toSet() }
        }
    }

    private fun request(change: SystemChange) {
        val ids = batch()
        requesting = viewModelScope.launch {
            val request = withContext(Dispatchers.IO) {
                when (change) {
                    SystemChange.Trash -> photos.buildTrashRequest(ids)
                    SystemChange.DeletePermanently -> photos.buildDeletePermanentlyRequest(ids)
                }
            }
            toScreen.send(SelectionEvent.Ask(request))
        }
    }

    private data class Asking(val change: SystemChange, val done: Int, val launched: Boolean = false) : Serializable
}
