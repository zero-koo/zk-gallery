package com.zerokoo.gallery.data.model

import android.net.Uri

/** Domain model returned by PhotoRepository. UI never sees Cursor/Entity rows. */
data class Photo(
    val mediaStoreId: Long,
    val contentUri: Uri,
    val displayName: String?,
    /** Resolved: DATE_TAKEN ?: DATE_MODIFIED. Null when both are null. */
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
