package com.zerokoo.gallery.feature.albums

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagOnPhotos
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.repository.TagRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** 태그 목록. 앨범과 따로 두어, 앨범을 보는 동안에는 태그를 세지 않는다. */
@HiltViewModel
class TagsViewModel
    @Inject
    constructor(
        repository: TagRepository,
    ) : ViewModel() {
        /** 아직 읽지 못했으면 null. */
        val tags: StateFlow<List<Tag>?> =
            repository.tagsFlow().stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)
    }

/** 사진에 태그를 달고 떼는 판. 누를 때마다 바로 저장한다. */
@HiltViewModel
class EditTagsViewModel
    @Inject
    constructor(
        private val repository: TagRepository,
    ) : ViewModel() {
        fun tagsOn(photoIds: Set<Long>): Flow<List<TagOnPhotos>> = repository.tagsOnFlow(photoIds)

        /** [onTagged] 는 단 태그의 id 를 받는다. */
        fun tag(
            path: TagPath,
            photoIds: Set<Long>,
            onTagged: (id: Long) -> Unit,
        ) {
            viewModelScope.launch { onTagged(repository.tag(path, photoIds)) }
        }

        fun setTag(
            id: Long,
            photoIds: Set<Long>,
            isOn: Boolean,
        ) {
            viewModelScope.launch { repository.setTag(id, photoIds, isOn) }
        }
    }
