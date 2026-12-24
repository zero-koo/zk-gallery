package com.zerokoo.gallery.feature.grid

import android.content.IntentSender
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.repository.AndroidPhotoMutations.Companion.MAX_URIS_PER_REQUEST
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.Hidden
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.TrashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.Serializable
import javax.inject.Inject

/** 시스템이 사용자에게 묻고 나서 하는 일. */
enum class SystemChange { Trash, Restore, DeletePermanently, EmptyTrash }

sealed interface SelectionEvent {
    /** [SelectionViewModel.onAsk] 가 참이면 창을 띄운다. 답은 [SelectionViewModel.onAnswer] 로 받는다. */
    data class Ask(val request: IntentSender) : SelectionEvent

    /** 휴지통에서 고른 사진 가운데 [count] 장이 그 사이에 지워졌거나 휴지통에서 빠졌다. */
    data class NotInTrash(val count: Int) : SelectionEvent

    /** 사용자가 허락하지 않았거나 기기가 하지 못했다. 앞의 [done] 장은 이미 끝났고 [left] 장은 그대로 있다. */
    data class Refused(val change: SystemChange, val done: Int, val left: Int) : SelectionEvent
}

/**
 * [ids] 가 비어 있으면 고르는 중이 아니다. 그 사이에 없어진 사진도 들어 있다.
 * [hidden] 은 방금 보내거나 지워서 목록에 있어도 가릴 사진이다.
 */
data class SelectionState(val ids: Set<Long>, val hidden: Hidden = Hidden())

/** 고른 사진과, 고른 사진으로 하는 일. 격자가 있는 화면마다 하나씩 있고, 화면을 돌리거나 앱이 끝났다 되살아나도 남는다. */
@HiltViewModel
class SelectionViewModel @Inject constructor(
    saved: SavedStateHandle,
    private val photos: PhotoRepository,
    private val favorites: FavoritesRepository,
    private val trash: TrashRepository,
    private val hidden: HiddenPhotos,
) : ViewModel() {

    private val selected = saved.getMutableStateFlow("selectedIds", LongArray(0))

    /** 시스템이 묻고 있는 일. 그동안 [selected] 는 바뀌지 않고, 그 앞의 [MAX_URIS_PER_REQUEST] 장을 묻고 있다. 답은 앱이 되살아난 뒤에 올 수도 있다. */
    private val asking = saved.getMutableStateFlow<Asking?>("asking", null)

    private val toScreen = Channel<SelectionEvent>(Channel.BUFFERED)
    val events: Flow<SelectionEvent> = toScreen.receiveAsFlow()
    private var requesting: Job? = null

    val state: StateFlow<SelectionState> = combine(selected, asking, hidden.state, ::shown)
        .stateIn(viewModelScope, SharingStarted.Eagerly, shown(selected.value, asking.value, hidden.state.value))

    /** 휴지통을 비우는 동안에도 [selected] 에 담지만 사용자가 고른 것은 아니다. */
    private fun shown(selected: LongArray, asking: Asking?, hidden: Hidden) =
        SelectionState(if (asking?.change == SystemChange.EmptyTrash) emptySet() else selected.toSet(), hidden)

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
        asking.value?.let { finish(it, isRefused = it.done > 0) }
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
        if (!allowed) return finish(answered, isRefused = true)
        val asked = batch()
        if (answered.change == SystemChange.Trash) return settle(answered, asked, failed = emptySet())
        // 결과를 보는 동안 앱이 끝나면 되살아난 뒤에 남은 것을 다시 묻는다.
        asking.value = answered.copy(launched = false)
        viewModelScope.launch {
            val failed = try {
                trash.stillTrashed(asked)
            } catch (_: IOException) {
                emptySet()
            }
            val lost = if (answered.change == SystemChange.Restore) trash.deletedAmong(asked) else emptySet()
            settle(answered, asked, failed, lost)
        }
    }

    /**
     * [failed] 는 허락을 받고도 휴지통에 그대로 있는 사진이고, [lost] 는 되돌리는 사이에 지워진 사진이다.
     * 하지 못한 것이 있으면 멈춘다. 같은 것을 끝없이 다시 묻지 않는다.
     */
    private fun settle(answered: Asking, asked: List<Long>, failed: Set<Long>, lost: Set<Long> = emptySet()) {
        val changed = asked.filter { it !in failed && it !in lost }
        when (answered.change) {
            SystemChange.Trash -> hidden.onTrashed(changed)
            SystemChange.Restore -> hidden.onRestored(changed)
            SystemChange.DeletePermanently, SystemChange.EmptyTrash -> hidden.onDeleted(changed)
        }
        // 결과를 보는 사이에 고르기를 끝냈다.
        if (asking.value == null) return
        selected.value = (failed + selected.value.drop(asked.size)).toLongArray()
        val next = Asking(answered.change, answered.done + changed.size, answered.missing + lost.size)
        when {
            failed.isNotEmpty() -> finish(next, isRefused = true)
            selected.value.isEmpty() -> finish(next, isRefused = false)
            else -> {
                asking.value = next
                request(next.change)
            }
        }
    }

    /** 시스템의 창이 덮고 있는 동안에는 알림을 볼 수 없으므로 모두 끝난 뒤에 알린다. */
    private fun finish(finished: Asking, isRefused: Boolean) {
        asking.value = null
        if (isRefused) toScreen.trySend(SelectionEvent.Refused(finished.change, finished.done, left = selected.value.size))
        if (finished.missing > 0) toScreen.trySend(SelectionEvent.NotInTrash(finished.missing))
        if (finished.change == SystemChange.EmptyTrash) selected.value = LongArray(0)
    }

    private fun batch(): List<Long> = selected.value.take(MAX_URIS_PER_REQUEST)

    private fun request(change: SystemChange) {
        requesting = viewModelScope.launch {
            try {
                if (change != SystemChange.Trash) dropNotInTrash()
            } catch (_: IOException) {
                asking.value?.let { finish(it, isRefused = true) }
                return@launch
            }
            val ids = batch()
            if (ids.isEmpty()) {
                asking.value?.let { finish(it, isRefused = false) }
                return@launch
            }
            val request = withContext(Dispatchers.IO) {
                when (change) {
                    SystemChange.Trash -> photos.buildTrashRequest(ids)
                    SystemChange.Restore -> trash.buildRestoreRequest(ids)
                    SystemChange.DeletePermanently, SystemChange.EmptyTrash -> trash.buildDeletePermanentlyRequest(ids)
                }
            }
            toScreen.send(SelectionEvent.Ask(request))
        }
    }

    /** 고르고 누르는 사이에 기한이 지나 지워졌거나 다른 앱이 되돌린 사진은 묻지 않는다. */
    private suspend fun dropNotInTrash() {
        val before = selected.value
        val still = trash.stillTrashed(before.asList())
        selected.value = before.filter { it in still }.toLongArray()
        asking.value = asking.value?.let { it.copy(missing = it.missing + before.size - selected.value.size) }
    }

    /** [missing] 은 하려고 보니 이미 휴지통에 없던 사진의 수다. */
    private data class Asking(val change: SystemChange, val done: Int, val missing: Int = 0, val launched: Boolean = false) : Serializable
}
