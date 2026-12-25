package com.zerokoo.gallery.data.repository

import kotlinx.coroutines.flow.Flow

interface FavoritesRepository {
    fun favoriteIdsFlow(): Flow<Set<Long>>

    fun isFavoriteFlow(id: Long): Flow<Boolean>

    suspend fun toggle(id: Long)

    suspend fun add(id: Long)

    suspend fun remove(id: Long)

    suspend fun addAll(ids: Collection<Long>)

    suspend fun removeAll(ids: Collection<Long>)
}
