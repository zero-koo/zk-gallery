package com.zerokoo.gallery.data.room.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.zerokoo.gallery.data.model.TagPath

/** 태그 하나. 위의 태그도 모두 줄이 있다. [key] 는 [TagPath.key] 이고 겹치지 않는다. */
@Entity(tableName = "tags", indices = [Index("key", unique = true)])
data class TagEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val path: String,
    val key: String,
)
