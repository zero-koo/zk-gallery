package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.room.entity.TagEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity
import kotlinx.coroutines.flow.Flow

/** 태그가 있으면 그 위의 태그도 늘 있다. 이름은 [create] 와 [rename] 으로만 쓴다. */
@Dao
interface TagDao {
    @Query("SELECT * FROM tags")
    fun allTagsFlow(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tag_members")
    fun allMembersFlow(): Flow<List<TagMemberEntity>>

    /** 이미 있으면 그 태그를 준다. 없는 위의 태그도 만든다. 있는 위의 태그는 먼저 적은 대로 둔다. */
    @Transaction
    suspend fun create(path: TagPath): TagEntity {
        val parent = path.parent?.let { TagPath(create(it).path) }
        val spelled = parent?.plus(path.names.last()) ?: path
        return withKey(spelled.key) ?: TagEntity(path = spelled.text, key = spelled.key).run { copy(id = insert(this)) }
    }

    /** 태그를 만들고 다는 것을 함께 저장한다. 사이에 앱이 꺼져도 단 사진이 없는 태그가 남지 않는다. */
    @Transaction
    suspend fun tag(
        path: TagPath,
        photoIds: Set<Long>,
    ): Long {
        val id = create(path).id
        addMembers(photoIds.map { TagMemberEntity(id, it) })
        return id
    }

    /**
     * 아래의 태그도 함께 옮긴다. 옮긴 자리에 이미 태그가 있으면 하나로 합친다. 그때도 [id] 의 태그가 남아, 열어 둔 화면이 그 태그를 잃지 않는다.
     */
    @Transaction
    suspend fun rename(
        id: Long,
        to: TagPath,
    ) {
        val old = withId(id) ?: return
        val moving = within(old.key).sortedBy { it.key.length }
        // 「with」를 「with/old」로 바꾸면 옛 자리와 새 자리가 겹친다. 먼저 자리를 비운다. 태그의 key 는 빗금으로 시작하지 않는다.
        moving.forEach { move(it.id, it.path, key = "/${it.id}") }
        val moved = HashMap<String, TagPath>()
        moving.forEach { tag ->
            val from = TagPath(tag.path)
            val parent = if (tag.id == id) to.parent?.let { TagPath(create(it).path) } else moved.getValue(checkNotNull(from.parent).key)
            val name = (if (tag.id == id) to else from).names.last()
            val wanted = parent?.plus(name) ?: TagPath(name)
            val taken = withKey(wanted.key)
            if (taken != null) {
                copyMembers(from = taken.id, to = tag.id)
                deleteById(taken.id)
            }
            val place = taken?.let { TagPath(it.path) } ?: wanted
            move(tag.id, place.text, place.key)
            moved[tag.key] = place
        }
    }

    /** 아래의 태그까지 지운다. 사진은 그대로다. */
    @Transaction
    suspend fun delete(id: Long) {
        within((withId(id) ?: return).key).forEach { deleteById(it.id) }
    }

    @Transaction
    suspend fun removeMembers(
        tagId: Long,
        ids: List<Long>,
    ) = ids.chunked(MAX_IDS_PER_QUERY).forEach { removeMembersInOneQuery(tagId, it) }

    /** 이미 단 사진은 그대로 둔다. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembers(members: List<TagMemberEntity>)

    @Query("SELECT DISTINCT mediaStoreId FROM tag_members")
    suspend fun referencedIds(): List<Long>

    @Query("DELETE FROM tag_members WHERE mediaStoreId IN (:ids)")
    suspend fun removeFromAllTags(ids: List<Long>)

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun withId(id: Long): TagEntity?

    @Query("SELECT * FROM tags WHERE `key` = :key")
    suspend fun withKey(key: String): TagEntity?

    /** 그 태그와 그 아래의 태그. */
    @Query("SELECT * FROM tags WHERE `key` = :key OR substr(`key`, 1, length(:key) + 1) = :key || '/'")
    suspend fun within(key: String): List<TagEntity>

    @Insert
    suspend fun insert(tag: TagEntity): Long

    @Query("UPDATE tags SET path = :path, `key` = :key WHERE id = :id")
    suspend fun move(
        id: Long,
        path: String,
        key: String,
    )

    @Query("INSERT OR IGNORE INTO tag_members (tagId, mediaStoreId) SELECT :to, mediaStoreId FROM tag_members WHERE tagId = :from")
    suspend fun copyMembers(
        from: Long,
        to: Long,
    )

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM tag_members WHERE tagId = :tagId AND mediaStoreId IN (:ids)")
    suspend fun removeMembersInOneQuery(
        tagId: Long,
        ids: List<Long>,
    )
}
