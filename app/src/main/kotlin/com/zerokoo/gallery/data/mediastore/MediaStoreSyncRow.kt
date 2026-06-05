package com.zerokoo.gallery.data.mediastore

data class MediaStoreSyncRow(
    val mediaStoreId: Long,
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
    val bucketId: Long?,
)
