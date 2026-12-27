package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagContents
import com.zerokoo.gallery.data.model.TagOnPhotos
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.model.tagOrder
import com.zerokoo.gallery.data.room.dao.TagDao
import com.zerokoo.gallery.data.room.entity.TagEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn

class TagRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val dao: TagDao,
) : TagRepository {
    override fun tagsFlow(): Flow<List<Tag>> =
        combine(source.visiblePhotos(), dao.allTagsFlow(), dao.allMembersFlow(), ::count)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    /** 앨범처럼 볼 수 있는 사진만 센다(ADR 0017). [visible] 은 최근 것부터다. */
    private fun count(
        visible: List<MediaStoreSyncRow>,
        tags: List<TagEntity>,
        members: List<TagMemberEntity>,
    ): List<Tag> {
        val tallies = tags.associate { it.key to Tally(it) }
        val counting =
            tags.associate { tag ->
                tag.id to generateSequence(TagPath(tag.path)) { it.parent }.mapNotNull { tallies[it.key] }.toList()
            }
        val tagsOf = members.groupBy({ it.mediaStoreId }, { it.tagId })
        visible.forEach { row -> tagsOf[row.mediaStoreId]?.forEach { tagId -> counting[tagId]?.forEach { it.count(row.photo) } } }
        return tallies.values.map { it.toTag() }.sortedWith(compareBy(tagOrder()) { it.path })
    }

    /** 같은 사진은 이어서 온다. 마지막에 센 것만 기억하면 두 번 세지 않는다. */
    private class Tally(
        private val tag: TagEntity,
    ) {
        private var count = 0
        private var cover: GridPhoto? = null
        private var last: GridPhoto? = null

        fun count(photo: GridPhoto) {
            if (photo === last) return
            last = photo
            count++
            if (cover == null) cover = photo
        }

        fun toTag() = Tag(tag.id, TagPath(tag.path), count, cover)
    }

    override fun contentsFlow(id: Long): Flow<TagContents?> =
        combine(dao.allTagsFlow(), dao.allMembersFlow()) { tags, members ->
            val path = tags.find { it.id == id }?.let { TagPath(it.path) } ?: return@combine null
            val (within, others) = tags.partition { it.id == id || TagPath(it.path).isUnder(path) }
            val ids = within.mapTo(HashSet()) { it.id }
            TagContents(
                path,
                photoIds = members.filter { it.tagId in ids }.mapTo(HashSet()) { it.mediaStoreId },
                lowerCount = within.size - 1,
                otherKeys = others.mapTo(HashSet()) { it.key },
            )
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override fun tagsOnFlow(photoIds: Set<Long>): Flow<List<TagOnPhotos>> =
        combine(dao.allTagsFlow(), dao.allMembersFlow()) { tags, members ->
            val counts = members.filter { it.mediaStoreId in photoIds }.groupingBy { it.tagId }.eachCount()
            tags.map { TagOnPhotos(it.id, TagPath(it.path), counts[it.id] ?: 0) }.sortedWith(compareBy(tagOrder()) { it.path })
        }.distinctUntilChanged().flowOn(Dispatchers.Default)

    override suspend fun tag(
        path: TagPath,
        photoIds: Set<Long>,
    ): Long = dao.tag(path, photoIds)

    override suspend fun setTag(
        id: Long,
        photoIds: Set<Long>,
        isOn: Boolean,
    ) = if (isOn) dao.addMembers(photoIds.map { TagMemberEntity(id, it) }) else dao.removeMembers(id, photoIds.toList())

    override suspend fun rename(
        id: Long,
        to: TagPath,
    ) = dao.rename(id, to)

    override suspend fun delete(id: Long) = dao.delete(id)
}
