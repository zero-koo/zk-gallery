package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE mediaStoreId = :id")
    suspend fun deleteById(id: Long)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE mediaStoreId = :id)")
    fun isFavorite(id: Long): Flow<Boolean>

    @Query("SELECT mediaStoreId FROM favorites ORDER BY addedAt DESC")
    fun favoriteIdsFlow(): Flow<List<Long>>

    @Query("SELECT mediaStoreId FROM favorites")
    suspend fun allIds(): List<Long>

    @Query("DELETE FROM favorites WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)
}
