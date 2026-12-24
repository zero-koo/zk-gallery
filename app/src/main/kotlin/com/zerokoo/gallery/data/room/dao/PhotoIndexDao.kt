package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.flow.Flow

/** 달력이 날짜로 나눌 사진. */
data class TakenRow(val mediaStoreId: Long, val dateTakenUtc: Long)

@Dao
interface PhotoIndexDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<PhotoIndexEntity>)

    @Query("DELETE FROM photo_index WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT * FROM photo_index")
    suspend fun rowsForSync(): List<PhotoIndexEntity>

    @Query("SELECT mediaStoreId FROM photo_index")
    suspend fun allIdsForSync(): List<Long>

    @Query("SELECT COUNT(*) FROM photo_index")
    suspend fun count(): Int

    /** 처음에 한 번, 그 뒤로 색인이 바뀔 때마다 나온다. */
    @Query("SELECT COUNT(*) FROM photo_index")
    fun countFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photo_index WHERE dateTakenUtc IS NULL")
    fun dateUnknownCount(): Flow<Int>

    /** 최근에 찍은 것부터. 끝은 넣지 않는다. */
    @Query("""
        SELECT mediaStoreId, dateTakenUtc FROM photo_index
        WHERE dateTakenUtc >= :startUtcMillis AND dateTakenUtc < :endUtcExclusiveMillis
        ORDER BY dateTakenUtc DESC, mediaStoreId DESC
    """)
    fun takenBetween(startUtcMillis: Long, endUtcExclusiveMillis: Long): Flow<List<TakenRow>>
}
