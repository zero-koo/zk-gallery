package com.zerokoo.gallery.data.model

enum class AlbumKind { System, Manual }

data class Album(
    val id: Long,
    val kind: AlbumKind,
    val name: String,
    val coverPhotoId: Long?,
    val photoCount: Int,
)
