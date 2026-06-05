package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.Album
import kotlinx.coroutines.flow.Flow

interface AlbumRepository {
    fun systemAlbumsFlow(): Flow<List<Album>>
    fun manualAlbumsFlow(): Flow<List<Album>>

    suspend fun createAlbum(name: String): Long
    suspend fun renameAlbum(id: Long, name: String)
    suspend fun deleteAlbum(id: Long)

    suspend fun addToAlbum(albumId: Long, photoIds: List<Long>)
    suspend fun removeFromAlbum(albumId: Long, photoIds: List<Long>)

    fun membersFlow(albumId: Long): Flow<List<Long>>
    suspend fun setCustomCover(albumId: Long, photoId: Long?)
}
