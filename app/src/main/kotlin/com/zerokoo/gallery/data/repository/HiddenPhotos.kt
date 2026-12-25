package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/** [inGrids] 는 휴지통 밖의 격자와 전체 화면, 달력의 칸에서, [inTrash] 는 휴지통에서 가릴 사진이다. */
data class Hidden(
    val inGrids: Set<Long> = emptySet(),
    val inTrash: Set<Long> = emptySet(),
)

/**
 * 이 앱에서 휴지통으로 보내거나, 되돌리거나, 완전히 지운 사진.
 * 색인은 몇 초 뒤에야 바뀌고, 가려져 있던 격자는 떠날 때의 목록을 먼저 그리므로 그동안 가린다.
 * 전체 화면에서 보낸 것을 돌아간 격자도 알아야 하므로 앱에 하나만 둔다.
 */
@Singleton
class HiddenPhotos
    @Inject
    constructor(
        private val source: MediaStorePhotoSource,
    ) {
        private val _state = MutableStateFlow(Hidden())
        val state: StateFlow<Hidden> = _state.asStateFlow()

        init {
            MainScope().launch { source.revision.collectLatest { showMovedElsewhere() } }
        }

        fun onTrashed(ids: Collection<Long>) = _state.update { Hidden(it.inGrids + ids, it.inTrash - ids.toSet()) }

        fun onRestored(ids: Collection<Long>) = _state.update { Hidden(it.inGrids - ids.toSet(), it.inTrash + ids) }

        fun onDeleted(ids: Collection<Long>) = _state.update { it.copy(inTrash = it.inTrash + ids) }

        /** 다른 앱이 되돌리거나 다시 버린 사진은 그곳에 다시 보인다. 묻는 사이에 새로 가린 것은 건드리지 않는다. */
        private suspend fun showMovedElsewhere() {
            val asked = _state.value
            if (asked == Hidden()) return
            val trashed = untilAnswered(source::queryTrashed).mapTo(HashSet()) { it.photo.mediaStoreId }
            _state.update { Hidden(it.inGrids - (asked.inGrids - trashed), it.inTrash - (asked.inTrash intersect trashed)) }
        }
    }
