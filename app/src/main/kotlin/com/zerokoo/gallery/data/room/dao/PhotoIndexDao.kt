package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.flow.Flow

/** Slim row used by the indexer for change detection. */
data class IndexSyncRow(val mediaStoreId: Long, val dateModified: Long)

/** SQL aggregate row used by Calendar. */
data class DayBucketRow(
    val dateUtcMillis: Long,
    val count: Int,
    val coverMediaStoreId: Long,
)

@Dao
interface PhotoIndexDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<PhotoIndexEntity>)

    @Query("DELETE FROM photo_index WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("SELECT mediaStoreId, dateModified FROM photo_index")
    suspend fun rowsForSync(): List<IndexSyncRow>

    @Query("SELECT mediaStoreId FROM photo_index")
    suspend fun allIdsForSync(): List<Long>

    @Query("SELECT COUNT(*) FROM photo_index")
    suspend fun count(): Int

    /** 처음에 한 번, 그 뒤로 색인이 바뀔 때마다 나온다. */
    @Query("SELECT COUNT(*) FROM photo_index")
    fun countFlow(): Flow<Int>

    @Query("SELECT COUNT(*) FROM photo_index WHERE dateTakenUtc IS NULL")
    fun dateUnknownCount(): Flow<Int>

    @Query("""
        WITH day_bins AS (
            SELECT
                ((dateTakenUtc / 86400000) * 86400000) AS dateUtcMillis,
                mediaStoreId,
                dateTakenUtc
            FROM photo_index
            WHERE dateTakenUtc IS NOT NULL
              AND dateTakenUtc >= :monthStartUtcMillis
              AND dateTakenUtc <  :monthEndUtcExclusiveMillis
        ),
        agg AS (
            SELECT dateUtcMillis, COUNT(*) AS count, MAX(dateTakenUtc) AS maxTaken
            FROM day_bins
            GROUP BY dateUtcMillis
        )
        SELECT
            agg.dateUtcMillis     AS dateUtcMillis,
            agg.count             AS count,
            (SELECT mediaStoreId
             FROM day_bins
             WHERE dateUtcMillis = agg.dateUtcMillis AND dateTakenUtc = agg.maxTaken
             LIMIT 1)             AS coverMediaStoreId
        FROM agg
        ORDER BY dateUtcMillis ASC
    """)
    fun dailyBucketsForMonth(
        monthStartUtcMillis: Long,
        monthEndUtcExclusiveMillis: Long,
    ): Flow<List<DayBucketRow>>
}
