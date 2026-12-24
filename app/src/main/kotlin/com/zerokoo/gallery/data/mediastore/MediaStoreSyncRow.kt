package com.zerokoo.gallery.data.mediastore

data class MediaStoreSyncRow(
    val mediaStoreId: Long,
    /** 찍은 때. 없으면 고친 때이고, 둘 다 없으면 null 이다. */
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
    val bucketId: Long?,
)
