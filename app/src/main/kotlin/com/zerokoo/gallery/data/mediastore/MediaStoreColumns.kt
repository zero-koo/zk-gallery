package com.zerokoo.gallery.data.mediastore

import android.provider.MediaStore

internal object MediaStoreColumns {
    /** Full projection used by getById(). */
    val FULL: Array<String> =
        arrayOf(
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
            // LATITUDE / LONGITUDE 는 안드로이드 10 부터 늘 비어 있다. 찍은 곳은 [PlaceReader] 가 파일에서 읽는다.
        )

    /** Slim projection used by queryRowsForSync(), 격자와 색인이 함께 쓴다. */
    val SYNC: Array<String> =
        arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.BUCKET_ID,
        )

    val TRASHED: Array<String> =
        arrayOf(
            MediaStore.Images.Media._ID,
            MediaStore.Images.Media.DATE_TAKEN,
            MediaStore.Images.Media.DATE_MODIFIED,
            MediaStore.Images.Media.DATE_EXPIRES,
        )

    /**
     * 날짜를 모르는 사진이 맨 앞이고 그 뒤로 최근 것부터다. 찍은 때가 없거나 0 이면 고친 때로, 앞날이면 지금으로 본다.
     * DATE_TAKEN 은 밀리초, DATE_MODIFIED 는 초다. QUERY_ARG_SORT_DIRECTION 은 마지막 열에만 걸리므로 SQL 로 적는다.
     */
    fun newestFirst(nowUtcMillis: Long): String {
        val taken = "COALESCE(NULLIF(${MediaStore.Images.Media.DATE_TAKEN}, 0), NULLIF(${MediaStore.Images.Media.DATE_MODIFIED}, 0) * 1000)"
        return "$taken IS NULL DESC, MIN($taken, $nowUtcMillis) DESC, ${MediaStore.Images.Media._ID} DESC"
    }
}
