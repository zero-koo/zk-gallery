package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

class AlbumRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val albumDao: AlbumDao,
    private val time: TimeProvider,
) : AlbumRepository {

    override fun systemAlbumsFlow(): Flow<List<Album>> = flow {
        val rows = source.queryRowsForSync().orEmpty()
        val byBucket = rows.groupBy { it.bucketId }
        val albums = byBucket.entries.mapNotNull { (bucketId, bucketRows) ->
            if (bucketId == null) return@mapNotNull null
            val cover = bucketRows.maxByOrNull { it.dateTakenUtc ?: it.dateModifiedUtc }?.mediaStoreId
                ?: return@mapNotNull null
            val name = source.getById(cover)?.bucketDisplayName ?: "Bucket $bucketId"
            Album(
                id = bucketId,
                kind = AlbumKind.System,
                name = name,
                coverPhotoId = cover,
                photoCount = bucketRows.size,
            )
        }.sortedByDescending { it.photoCount }
        emit(albums)
    }

    override fun manualAlbumsFlow(): Flow<List<Album>> =
        albumDao.allAlbumsFlow().map { rows ->
            rows.map { row ->
                Album(
                    id = row.id,
                    kind = AlbumKind.Manual,
                    name = row.name,
                    coverPhotoId = row.customCoverMediaStoreId,
                    photoCount = 0,
                )
            }
        }

    override suspend fun createAlbum(name: String): Long =
        albumDao.createAlbum(name, time.nowUtcMillis())

    override suspend fun renameAlbum(id: Long, name: String) = albumDao.renameAlbum(id, name)
    override suspend fun deleteAlbum(id: Long) = albumDao.deleteAlbum(id)

    override suspend fun addToAlbum(albumId: Long, photoIds: List<Long>) {
        val now = time.nowUtcMillis()
        albumDao.addMembers(photoIds.map { AlbumMemberEntity(albumId, it, now) })
    }

    override suspend fun removeFromAlbum(albumId: Long, photoIds: List<Long>) =
        albumDao.removeMembers(albumId, photoIds)

    override fun membersFlow(albumId: Long): Flow<List<Long>> = albumDao.memberIdsFlow(albumId)

    override suspend fun setCustomCover(albumId: Long, photoId: Long?) =
        albumDao.setCustomCover(albumId, photoId)
}
