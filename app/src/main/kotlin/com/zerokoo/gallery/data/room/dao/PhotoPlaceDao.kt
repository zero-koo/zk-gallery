package com.zerokoo.gallery.data.room.dao

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity
import kotlinx.coroutines.flow.Flow

/** 읽지 못한 사진은 사진이 바뀌거나 색인을 다시 만들기 전까지 이만큼만 다시 읽는다. */
const val MAX_FAILED_READS = 3

/** 사진의 판. 사진을 고치면 [dateModified] 가 달라진다. */
data class PhotoVersion(
    val mediaStoreId: Long,
    val dateModified: Long,
)

/** 찍은 곳을 읽을 사진. [failedReads] 는 이 판을 읽지 못한 횟수다. */
data class UnreadPhoto(
    @Embedded val version: PhotoVersion,
    val failedReads: Int,
)

/** `west` 가 `east` 보다 크면 날짜 변경선을 걸친 영역이다. */
const val PHOTOS_IN_AREA = """
    SELECT p.mediaStoreId, p.latitude, p.longitude, i.dateTakenUtc
    FROM photo_place p JOIN photo_index i ON i.mediaStoreId = p.mediaStoreId
    WHERE p.latitude BETWEEN :south AND :north AND CASE WHEN :west <= :east
        THEN p.longitude BETWEEN :west AND :east
        ELSE p.longitude >= :west OR p.longitude <= :east END
"""

@Dao
interface PhotoPlaceDao {
    /** 최근에 찍은 것부터. */
    @Query(
        """
        SELECT i.mediaStoreId, i.dateModified, IFNULL(p.failedReads, 0) AS failedReads
        FROM photo_index i LEFT JOIN photo_place p ON p.mediaStoreId = i.mediaStoreId AND p.dateModified = i.dateModified
        WHERE p.mediaStoreId IS NULL OR p.failedReads BETWEEN 1 AND $MAX_FAILED_READS - 1
        ORDER BY i.dateTakenUtc DESC
    """,
    )
    suspend fun unread(): List<UnreadPhoto>

    /** [ids] 가운데 색인에 있는 사진의 지금 판. */
    @Query("SELECT mediaStoreId, dateModified FROM photo_index WHERE mediaStoreId IN (:ids)")
    suspend fun indexed(ids: List<Long>): List<PhotoVersion>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(rows: List<PhotoPlaceEntity>)

    /** 모두 다시 읽게 한다. 다시 읽을 때까지 전에 읽은 곳은 남는다. */
    @Query("UPDATE photo_place SET dateModified = -1, failedReads = 0")
    suspend fun markAllUnread()

    @Query("DELETE FROM photo_place WHERE mediaStoreId IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM photo_place")
    suspend fun deleteAll()

    @Query(PHOTOS_IN_AREA)
    fun photosIn(
        south: Double,
        west: Double,
        north: Double,
        east: Double,
    ): Flow<List<PlacedPhoto>>
}
