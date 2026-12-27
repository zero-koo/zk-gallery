package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/** 사진에 바로 단 태그. 위의 태그는 적지 않는다. */
@Entity(
    tableName = "tag_members",
    primaryKeys = ["tagId", "mediaStoreId"],
    foreignKeys = [
        ForeignKey(
            entity = TagEntity::class,
            parentColumns = ["id"],
            childColumns = ["tagId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("mediaStoreId")],
)
data class TagMemberEntity(
    val tagId: Long,
    val mediaStoreId: Long,
)
