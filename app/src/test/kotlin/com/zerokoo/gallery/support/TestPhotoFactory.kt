package com.zerokoo.gallery.support

import androidx.core.net.toUri
import com.zerokoo.gallery.data.model.Photo

object TestPhotoFactory {
    fun photo(
        id: Long,
        dateTakenUtc: Long? = 1_700_000_000_000L,
        dateModifiedUtc: Long = 1_700_000_000_000L,
        bucketId: Long? = 1L,
        bucketDisplayName: String? = "Camera",
        displayName: String? = "IMG_$id.jpg",
        isTrashed: Boolean = false,
        isFavorite: Boolean = false,
        expiresUtc: Long? = null,
    ) = Photo(
        mediaStoreId = id,
        contentUri = "content://media/external/images/media/$id".toUri(),
        displayName = displayName,
        dateTakenUtc = dateTakenUtc,
        dateModifiedUtc = dateModifiedUtc,
        bucketId = bucketId,
        bucketDisplayName = bucketDisplayName,
        width = 1080,
        height = 1920,
        mimeType = "image/jpeg",
        sizeBytes = 2_500_000L,
        orientationDegrees = 0,
        isTrashed = isTrashed,
        expiresUtc = expiresUtc,
        isFavorite = isFavorite,
    )
}
