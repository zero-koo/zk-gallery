package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 사진의 찍은 곳을 읽은 결과. 줄이 없으면 아직 읽지 않은 것이다. 색인과 표를 나눈 까닭은 docs/adr/0022.
 *
 * [dateModified] 는 읽은 판이다. `photo_index` 의 것과 다르면 사진이 바뀌었으니 다시 읽는다.
 * [failedReads] 가 0 이고 [latitude] 가 비어 있으면 찍은 곳이 없는 사진이고, 0 보다 크면 읽지 못한 사진이다.
 */
@Entity(tableName = "photo_place", indices = [Index("latitude", "longitude")])
data class PhotoPlaceEntity(
    @PrimaryKey val mediaStoreId: Long,
    val dateModified: Long,
    val latitude: Double?,
    val longitude: Double?,
    val failedReads: Int,
)
