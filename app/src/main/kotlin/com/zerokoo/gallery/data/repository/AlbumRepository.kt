package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumPhotos
import kotlinx.coroutines.flow.Flow

/** 앨범의 사진은 볼 수 있는 것만 있고, 사진이 바뀌면 다시 보낸다. */
interface AlbumRepository {
    /** 내 앨범은 나중에 만든 것부터, 그 뒤에 기기 앨범은 사진이 많은 것부터. */
    fun albumsFlow(): Flow<List<Album>>

    /** 앨범 하나와, 격자에 놓을 그 앨범의 사진. */
    fun photosFlow(key: AlbumKey): Flow<AlbumPhotos>

    /** 만든 앨범의 id. */
    suspend fun createAlbum(name: String): Long

    suspend fun renameAlbum(
        id: Long,
        name: String,
    )

    /** 앨범만 지운다. 사진은 기기에 남는다. */
    suspend fun deleteAlbum(id: Long)

    /** 새로 들어간 장수. 이미 있던 사진은 세지 않고, 넣은 때도 그대로 둔다. */
    suspend fun addToAlbum(
        albumId: Long,
        photoIds: List<Long>,
    ): Int

    /** 앨범에서만 뺀다. 사진은 기기에 남는다. */
    suspend fun removeFromAlbum(
        albumId: Long,
        photoIds: List<Long>,
    )

    /** [photoId] 가 null 이면 가장 나중에 넣은 사진이 표지다. */
    suspend fun setCustomCover(
        albumId: Long,
        photoId: Long?,
    )
}
