package com.zerokoo.gallery.data.mediastore

import com.zerokoo.gallery.data.model.GridPhoto

data class MediaStoreSyncRow(
    val photo: GridPhoto,
    val bucketId: Long?,
) {
    val mediaStoreId: Long get() = photo.mediaStoreId
}
