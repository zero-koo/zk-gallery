package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.flow.Flow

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

    @Query("SELECT MIN(dateTakenUtc) FROM photo_index")
    fun oldestTaken(): Flow<Long?>

    /** 찍은 때를 모르는 사진. 격자의 「날짜 모름」과 순서가 같다. */
    @Query(
        """
        SELECT mediaStoreId, dateTakenUtc, dateModified AS dateModifiedUtc FROM photo_index
        WHERE dateTakenUtc IS NULL
        ORDER BY mediaStoreId DESC
    """,
    )
    fun dateUnknown(): Flow<List<GridPhoto>>

    /** 최근에 찍은 것부터. 끝은 넣지 않는다. */
    @Query(
        """
        SELECT mediaStoreId, dateTakenUtc, dateModified AS dateModifiedUtc FROM photo_index
        WHERE dateTakenUtc >= :startUtcMillis AND dateTakenUtc < :endUtcExclusiveMillis
        ORDER BY dateTakenUtc DESC, mediaStoreId DESC
    """,
    )
    fun takenBetween(
        startUtcMillis: Long,
        endUtcExclusiveMillis: Long,
    ): Flow<List<GridPhoto>>
}
