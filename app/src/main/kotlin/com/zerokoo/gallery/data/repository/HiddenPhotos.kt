package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 이 앱에서 휴지통으로 보내거나 지운 사진. 색인은 몇 초 뒤에야 바뀌고, 가려져 있던 격자는 떠날 때의 목록을 먼저 그리므로 그동안 가린다.
 * 전체 화면에서 보낸 것을 돌아간 격자도 알아야 하므로 앱에 하나만 둔다.
 */
@Singleton
class HiddenPhotos @Inject constructor(private val source: MediaStorePhotoSource) {

    private val _ids = MutableStateFlow(emptySet<Long>())
    val ids: StateFlow<Set<Long>> = _ids.asStateFlow()

    init {
        MainScope().launch { source.revision.collect { showRestored() } }
    }

    fun hide(ids: Collection<Long>) = _ids.update { it + ids }

    /** 다른 앱이 되돌린 사진은 다시 보인다. 묻는 사이에 새로 가린 것은 건드리지 않는다. */
    private suspend fun showRestored() {
        val asked = _ids.value.ifEmpty { return }
        val trashed = source.queryTrashedIds()?.toSet() ?: return
        _ids.update { it - (asked - trashed) }
    }
}
