package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.repository.TagRepository
import kotlinx.coroutines.flow.emptyFlow

/** 태그를 쓰지 않는 테스트의 자리. */
object NoTags : TagRepository {
    override fun tagsFlow() = emptyFlow<Nothing>()

    override fun contentsFlow(id: Long) = emptyFlow<Nothing>()

    override fun tagsOnFlow(photoIds: Set<Long>) = emptyFlow<Nothing>()

    override suspend fun tag(
        path: TagPath,
        photoIds: Set<Long>,
    ): Long = error("not used")

    override suspend fun setTag(
        id: Long,
        photoIds: Set<Long>,
        isOn: Boolean,
    ) = error("not used")

    override suspend fun rename(
        id: Long,
        to: TagPath,
    ) = error("not used")

    override suspend fun delete(id: Long) = error("not used")
}
