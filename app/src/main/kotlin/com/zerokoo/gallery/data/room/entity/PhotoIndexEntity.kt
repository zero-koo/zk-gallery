package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "photo_index",
    indices = [
        Index("dateTakenUtc"),
        Index("bucketId"),
        Index("dateModified"),
    ],
)
data class PhotoIndexEntity(
    @PrimaryKey val mediaStoreId: Long,
    val dateTakenUtc: Long?,
    val dateModified: Long,
    val bucketId: Long?,
    // No lat/lng in v1. See docs/adr/0005.
)
