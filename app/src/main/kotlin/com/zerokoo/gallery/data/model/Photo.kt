package com.zerokoo.gallery.data.model

import android.net.Uri

/** Domain model returned by PhotoRepository. UI never sees Cursor/Entity rows. */
data class Photo(
    val mediaStoreId: Long,
    val contentUri: Uri,
    val displayName: String?,
    /** 찍은 때. 없으면 고친 때이고, 둘 다 없으면 null 이다. */
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
    val bucketId: Long?,
    val bucketDisplayName: String?,
    val width: Int?,
    val height: Int?,
    val mimeType: String?,
    val sizeBytes: Long?,
    val orientationDegrees: Int,
    val isTrashed: Boolean,
    val expiresUtc: Long?,
    val isFavorite: Boolean = false,
)
