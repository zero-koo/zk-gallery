package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.AlbumPhotos
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.STRIP_PHOTOS
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.ZoneId

class AlbumRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val albumDao: AlbumDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
) : AlbumRepository {
    override fun albumsFlow(): Flow<List<Album>> {
        val visible =
            source.visiblePhotos().map { rows ->
                val folders =
                    rows.groupBy { it.bucketId }.mapNotNull { (id, inFolder) ->
                        id?.let { systemAlbum(id, inFolder.map(MediaStoreSyncRow::photo)) }
                    }
                rows to folders.sortedByDescending { it.count }
            }
        return combine(visible, albumDao.allAlbumsFlow(), albumDao.allMembersFlow()) { (rows, system), albums, members ->
            val inAnyAlbum = members.mapTo(HashSet()) { it.mediaStoreId }
            val candidates = rows.filter { it.mediaStoreId in inAnyAlbum }
            val membersOf = members.groupBy { it.albumId }
            albums.map { it.withPhotos(membersOf[it.id].orEmpty(), candidates).first } + system
        }.distinctUntilChanged().flowOn(Dispatchers.Default)
    }

    override fun photosFlow(key: AlbumKey): Flow<AlbumPhotos> {
        val album: Flow<Pair<Album?, List<GridPhoto>>> =
            when (key.kind) {
                AlbumKind.System -> {
                    source.visiblePhotos().map { rows ->
                        val photos = rows.filter { it.bucketId == key.id }.map { it.photo }
                        if (photos.isEmpty()) null to photos else systemAlbum(key.id, photos) to photos
                    }
                }

                AlbumKind.Manual -> {
                    combine(source.visiblePhotos(), albumDao.albumFlow(key.id), albumDao.membersFlow(key.id)) { rows, album, members ->
                        album?.withPhotos(members, rows) ?: (null to emptyList())
                    }
                }
            }
        return combine(album, zones) { (found, photos), zone -> AlbumPhotos(found, photos.byMonth(zone, time.nowUtcMillis())) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)
    }

    /** [photos] 는 최근 것부터이고 비어 있지 않다. 폴더의 이름은 얇은 목록에 없어 표지에서 읽는다. */
    private suspend fun systemAlbum(
        id: Long,
        photos: List<GridPhoto>,
    ): Album {
        val cover = photos.first()
        return Album(
            AlbumKey(AlbumKind.System, id),
            source.getById(cover.mediaStoreId)?.bucketDisplayName,
            cover,
            photos.size,
            strip = photos.take(STRIP_PHOTOS),
        )
    }

    /** 기록에는 휴지통에 있거나 권한이 없어 보이지 않는 사진도 있다(ADR 0011). [visible] 에 있는 것만 센다. */
    private fun AlbumEntity.withPhotos(
        members: List<AlbumMemberEntity>,
        visible: List<MediaStoreSyncRow>,
    ): Pair<Album, List<GridPhoto>> {
        val addedAt = members.associate { it.mediaStoreId to it.addedAt }
        val photos = visible.filter { it.mediaStoreId in addedAt }.map { it.photo }
        val chosen = photos.firstOrNull { it.mediaStoreId == customCoverMediaStoreId }
        val album =
            Album(
                key = AlbumKey(AlbumKind.Manual, id),
                name = name,
                // 한꺼번에 넣은 사진은 넣은 때가 같다. 그 가운데서는 가장 최근 사진이다.
                cover = chosen ?: photos.maxByOrNull { addedAt.getValue(it.mediaStoreId) },
                count = photos.size,
                hasChosenCover = chosen != null,
                strip = (listOfNotNull(chosen).asSequence() + photos.asSequence().filter { it != chosen }).take(STRIP_PHOTOS).toList(),
            )
        return album to photos
    }

    override suspend fun createAlbum(name: String): Long = albumDao.createAlbum(name, time.nowUtcMillis())

    override suspend fun renameAlbum(
        id: Long,
        name: String,
    ) = albumDao.renameAlbum(id, name)

    override suspend fun deleteAlbum(id: Long) = albumDao.deleteAlbum(id)

    override suspend fun addToAlbum(
        albumId: Long,
        photoIds: List<Long>,
    ): Int {
        val now = time.nowUtcMillis()
        return albumDao.addMembers(photoIds.map { AlbumMemberEntity(albumId, it, now) }).count { it >= 0 }
    }

    override suspend fun removeFromAlbum(
        albumId: Long,
        photoIds: List<Long>,
    ) = albumDao.removeMembers(albumId, photoIds)

    override suspend fun setCustomCover(
        albumId: Long,
        photoId: Long?,
    ) = albumDao.setCustomCover(albumId, photoId)
}
