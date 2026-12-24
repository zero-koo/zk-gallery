package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface FavoriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: FavoriteEntity)

    /** 이미 별이 있는 사진은 별을 준 때를 그대로 둔다. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(entities: List<FavoriteEntity>)

    @Transaction
    suspend fun removeAll(ids: List<Long>) = ids.chunked(MAX_IDS_PER_QUERY).forEach { deleteByIds(it) }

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
