package com.zerokoo.gallery.data.mediastore

import android.provider.MediaStore

internal object MediaStoreColumns {

    /** Full projection used by pagingSource() and getById(). */
    val FULL: Array<String> = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.DISPLAY_NAME,
        MediaStore.Images.Media.BUCKET_ID,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Images.Media.WIDTH,
        MediaStore.Images.Media.HEIGHT,
        MediaStore.Images.Media.MIME_TYPE,
        MediaStore.Images.Media.SIZE,
        MediaStore.Images.Media.IS_TRASHED,
        MediaStore.Images.Media.DATE_EXPIRES,
        MediaStore.Images.Media.ORIENTATION,
        // LATITUDE / LONGITUDE deliberately omitted in v1 — see docs/adr/0005.
    )

    /** Slim projection used by the indexer's queryRowsForSync(). */
    val SYNC: Array<String> = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_TAKEN,
        MediaStore.Images.Media.DATE_MODIFIED,
        MediaStore.Images.Media.BUCKET_ID,
    )

    const val ARG_LIMIT = android.content.ContentResolver.QUERY_ARG_LIMIT
    const val ARG_OFFSET = android.content.ContentResolver.QUERY_ARG_OFFSET
    const val ARG_SORT_COLUMNS = android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS
    const val ARG_SORT_DIRECTION = android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION
}
