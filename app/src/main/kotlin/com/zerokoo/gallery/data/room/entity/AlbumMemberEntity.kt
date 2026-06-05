package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "album_members",
    primaryKeys = ["albumId", "mediaStoreId"],
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("albumId"), Index("mediaStoreId")],
)
data class AlbumMemberEntity(
    val albumId: Long,
    val mediaStoreId: Long,
    val addedAt: Long,
)
