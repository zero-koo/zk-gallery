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
import kotlinx.coroutines.delay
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
    data class Ask(
        val request: IntentSender,
    ) : SelectionEvent

    /** 휴지통에서 고른 사진 가운데 [count] 장이 그 사이에 지워졌거나 휴지통에서 빠졌다. */
    data class NotInTrash(
        val count: Int,
    ) : SelectionEvent

    /** 사용자가 허락하지 않았거나 기기가 하지 못했다. 앞의 [done] 장은 이미 끝났고 [left] 장은 그대로 있다. */
    data class Refused(
        val change: SystemChange,
        val done: Int,
        val left: Int,
    ) : SelectionEvent
}

/**
 * [ids] 에는 그 사이에 없어진 사진도 들어 있다. [isStarted] 는 고르기를 시작하고 아직 한 장도 고르지 않은 동안이다.
 * [hidden] 은 방금 보내거나 되돌리거나 지워서 목록에 있어도 가릴 사진이다.
 */
data class SelectionState(
    val ids: Set<Long>,
    val hidden: Hidden = Hidden(),
    val isStarted: Boolean = false,
)

/** 고른 사진과, 고른 사진으로 하는 일. 격자가 있는 화면마다 하나씩 있고, 화면을 돌리거나 앱이 끝났다 되살아나도 남는다. */
@HiltViewModel
class SelectionViewModel
    @Inject
    constructor(
        saved: SavedStateHandle,
        private val photos: PhotoRepository,
        private val favorites: FavoritesRepository,
        private val trash: TrashRepository,
        private val hidden: HiddenPhotos,
    ) : ViewModel() {
        /** 고르는 중이 아니면 null, 고르기를 시작하고 아직 고르지 않았으면 비어 있다. */
        private val selected = saved.getMutableStateFlow<LongArray?>("selectedIds", null)

        /** 시스템이 묻고 있는 일. 그동안 사용자는 [selected] 를 바꿀 수 없고, 그 앞의 [MAX_URIS_PER_REQUEST] 장을 묻고 있다. 답은 앱이 되살아난 뒤에 올 수도 있다. */
        private val asking = saved.getMutableStateFlow<Asking?>("asking", null)

        private val toScreen = Channel<SelectionEvent>(Channel.BUFFERED)
        val events: Flow<SelectionEvent> = toScreen.receiveAsFlow()
        private var requesting: Job? = null

        private val ids: LongArray get() = selected.value ?: LongArray(0)

        val state: StateFlow<SelectionState> =
            combine(selected, asking, hidden.state, ::shown)
                .stateIn(viewModelScope, SharingStarted.Eagerly, shown(selected.value, asking.value, hidden.state.value))

        private fun shown(
            selected: LongArray?,
            asking: Asking?,
            hidden: Hidden,
        ): SelectionState {
            val ids = if (asking?.isSelection == false) null else selected
            return SelectionState(ids?.toSet().orEmpty(), hidden, isStarted = asking == null && ids?.isEmpty() == true)
        }

        fun start() {
            if (asking.value == null) selected.value = LongArray(0)
        }

        fun select(ids: Set<Long>) {
            if (asking.value != null) return
            // 마지막 한 장을 빼면 끝난다.
            selected.value = ids.toLongArray().takeIf { it.isNotEmpty() }
        }

        init {
            when (asking.value?.step) {
                // 창을 띄우기 전에 앱이 끝났으면 답이 오지 않는다. 다시 묻는다.
                Step.Requesting -> request()

                Step.Checking -> check()

                Step.Asked, null -> Unit
            }
        }

        /** 나눠 묻는 사이에 끝내도 이미 끝난 것은 알린다. */
        fun end() {
            val asked = asking.value
            if (asked?.step == Step.Checking) {
                // 허락받은 것이 몇 장 되었는지는 확인이 끝나야 안다. 그때 알리고 더 묻지 않는다.
                asking.value = asked.copy(ended = true)
                return
            }
            requesting?.cancel()
            asked?.let { finish(it, isRefused = it.done > 0) }
            selected.value = null
        }

        suspend fun mimeType(photoId: Long): String? = photos.getById(photoId)?.mimeType

        fun setFavorite(
            ids: Set<Long>,
            isFavorite: Boolean,
        ) {
            viewModelScope.launch { if (isFavorite) favorites.addAll(ids) else favorites.removeAll(ids) }
        }

        /** 한 요청에 다 담지 못하면 허락을 받을 때마다 다음을 묻는다. 새 요청은 앞의 요청을 취소하므로 이미 묻고 있으면 아무것도 하지 않는다. */
        fun ask(
            change: SystemChange,
            ids: Set<Long>,
        ) {
            if (ids.isEmpty() || !asking.compareAndSet(null, Asking(change))) return
            selected.value = ids.toLongArray()
            request()
        }

        /** 창을 띄우기 바로 전에 부른다. 그 사이에 고르기를 끝냈으면 거짓이다. */
        fun onAsk(): Boolean {
            asking.value = asking.value?.copy(step = Step.Asked) ?: return false
            return true
        }

        fun onAnswer(allowed: Boolean) {
            val answered = asking.value ?: return
            if (!allowed) return finish(answered, isRefused = true)
            if (answered.change == SystemChange.Trash) return settle(answered, failed = emptySet(), lost = emptySet())
            asking.value = answered.copy(step = Step.Checking)
            check()
        }

        /** 허락받은 일을 기기가 정말 했는지 휴지통에서 확인한다. 읽지 못하면 되었다고도 안 되었다고도 할 수 없어 다시 읽는다. */
        private fun check() {
            viewModelScope.launch {
                val asked = batch()
                var failed: Set<Long>? = null
                while (failed == null) {
                    failed =
                        try {
                            trash.stillTrashed(asked)
                        } catch (_: IOException) {
                            delay(1_000L)
                            null
                        }
                }
                val lost = if (asking.value?.change == SystemChange.Restore) trash.deletedAmong(asked) else emptySet()
                asking.value?.let { settle(it, failed, lost) }
            }
        }

        /**
         * [failed] 는 허락을 받고도 휴지통에 그대로 있는 사진이고, [lost] 는 되돌리는 사이에 지워진 사진이다.
         * 하지 못한 것이 있으면 멈춘다. 같은 것을 끝없이 다시 묻지 않는다.
         */
        private fun settle(
            answered: Asking,
            failed: Set<Long>,
            lost: Set<Long>,
        ) {
            val asked = batch()
            val changed = asked.filter { it !in failed && it !in lost }
            when (answered.change) {
                SystemChange.Trash -> hidden.onTrashed(changed)
                SystemChange.Restore -> hidden.onRestored(changed)
                SystemChange.DeletePermanently, SystemChange.EmptyTrash -> hidden.onDeleted(changed)
            }
            selected.value = (failed + ids.drop(asked.size)).toLongArray()
            val next = answered.copy(step = Step.Requesting, done = answered.done + changed.size, missing = answered.missing + lost.size)
            when {
                ids.isEmpty() -> {
                    finish(next, isRefused = false)
                }

                failed.isNotEmpty() || next.ended -> {
                    finish(next, isRefused = true)
                }

                else -> {
                    asking.value = next
                    request()
                }
            }
        }

        /** 시스템의 창이 덮고 있는 동안에는 알림을 볼 수 없으므로 모두 끝난 뒤에 알린다. */
        private fun finish(
            finished: Asking,
            isRefused: Boolean,
        ) {
            if (isRefused) toScreen.trySend(SelectionEvent.Refused(finished.change, finished.done, left = ids.size))
            if (finished.missing > 0) toScreen.trySend(SelectionEvent.NotInTrash(finished.missing))
            // 남은 것이 없는데 비워 두면 고르기를 새로 시작한 것이 된다.
            if (!finished.isSelection || ids.isEmpty()) selected.value = null
            asking.value = null
        }

        private fun batch(): List<Long> = ids.take(MAX_URIS_PER_REQUEST)

        private fun request() {
            val change = asking.value?.change ?: return
            requesting =
                viewModelScope.launch {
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
                    val request =
                        withContext(Dispatchers.IO) {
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
            val before = ids
            val still = trash.stillTrashed(before.asList())
            selected.value = before.filter { it in still }.toLongArray()
            asking.value = asking.value?.let { it.copy(missing = it.missing + before.size - ids.size) }
        }

        /** Checking 은 허락을 받고 기기가 정말 했는지 보는 중이다. */
        private enum class Step { Requesting, Asked, Checking }

        /** [missing] 은 하려고 보니 이미 휴지통에 없던 사진의 수다. [ended] 는 확인하는 사이에 사용자가 고르기를 끝냈다는 뜻이다. */
        private data class Asking(
            val change: SystemChange,
            val step: Step = Step.Requesting,
            val done: Int = 0,
            val missing: Int = 0,
            val ended: Boolean = false,
        ) : Serializable {
            /** [selected] 가 사용자가 고른 것인지. 휴지통을 비우는 동안에는 비울 사진이 들어 있다. */
            val isSelection get() = change != SystemChange.EmptyTrash && !ended

            private companion object {
                const val serialVersionUID = 1L
            }
        }
    }
