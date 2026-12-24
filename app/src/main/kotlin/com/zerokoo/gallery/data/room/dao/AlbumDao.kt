package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import kotlinx.coroutines.flow.Flow

/** API 30 의 SQLite 는 한 질의에 변수를 999개까지만 받는다. */
const val MAX_IDS_PER_QUERY = 500

@Dao
interface AlbumDao {

    @Query("INSERT INTO albums (name, customCoverMediaStoreId, createdAt) VALUES (:name, NULL, :createdAt)")
    suspend fun createAlbum(name: String, createdAt: Long): Long

    @Query("UPDATE albums SET name = :name WHERE id = :id")
    suspend fun renameAlbum(id: Long, name: String)

    @Query("UPDATE albums SET customCoverMediaStoreId = :coverId WHERE id = :id")
    suspend fun setCustomCover(id: Long, coverId: Long?)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteAlbum(id: Long)

    @Query("SELECT * FROM albums ORDER BY createdAt DESC")
    fun allAlbumsFlow(): Flow<List<AlbumEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun addMembers(members: List<AlbumMemberEntity>)

    @Transaction
    suspend fun removeMembers(albumId: Long, ids: List<Long>) =
        ids.chunked(MAX_IDS_PER_QUERY).forEach { removeMembersInOneQuery(albumId, it) }

    @Query("DELETE FROM album_members WHERE albumId = :albumId AND mediaStoreId IN (:ids)")
    suspend fun removeMembersInOneQuery(albumId: Long, ids: List<Long>)

    @Query("SELECT mediaStoreId FROM album_members WHERE albumId = :albumId ORDER BY addedAt DESC")
    fun memberIdsFlow(albumId: Long): Flow<List<Long>>

    @Query("""
        SELECT mediaStoreId FROM album_members
        UNION
        SELECT customCoverMediaStoreId FROM albums WHERE customCoverMediaStoreId IS NOT NULL
    """)
    suspend fun referencedIds(): List<Long>

    @Query("DELETE FROM album_members WHERE mediaStoreId IN (:ids)")
    suspend fun removeFromAllAlbums(ids: List<Long>)

    @Query("UPDATE albums SET customCoverMediaStoreId = NULL WHERE customCoverMediaStoreId IN (:ids)")
    suspend fun clearCustomCovers(ids: List<Long>)
}
