package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class FavoritesRepositoryImpl(
    private val dao: FavoriteDao,
    private val time: TimeProvider,
) : FavoritesRepository {

    override fun favoriteIdsFlow(): Flow<Set<Long>> =
        dao.favoriteIdsFlow().map { it.toSet() }

    override fun isFavoriteFlow(id: Long): Flow<Boolean> = dao.isFavorite(id)

    override suspend fun toggle(id: Long) {
        // Read-then-write isn't fully race-safe but is fine here — toggle is called
        // from the UI on user-driven events, never concurrently for the same id.
        val isFav = dao.isFavorite(id).first()
        if (isFav) dao.deleteById(id) else dao.insert(FavoriteEntity(id, time.nowUtcMillis()))
    }

    override suspend fun add(id: Long) = addAll(listOf(id))

    override suspend fun remove(id: Long) {
        dao.deleteById(id)
    }

    override suspend fun addAll(ids: Collection<Long>) {
        val now = time.nowUtcMillis()
        dao.insertMissing(ids.map { FavoriteEntity(it, now) })
    }

    override suspend fun removeAll(ids: Collection<Long>) = dao.removeAll(ids.toList())
}
