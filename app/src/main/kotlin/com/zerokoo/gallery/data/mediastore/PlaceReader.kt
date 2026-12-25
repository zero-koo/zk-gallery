package com.zerokoo.gallery.data.mediastore

import com.zerokoo.gallery.data.model.Place

/** 사진 파일에서 찍은 곳을 읽는다. */
interface PlaceReader {
    /** 가리지 않은 원본을 읽을 권한이 있는지. */
    fun isPermitted(): Boolean

    suspend fun read(mediaStoreId: Long): PlaceReading
}

sealed interface PlaceReading {
    data class Found(
        val place: Place,
    ) : PlaceReading

    /** 읽었고, 찍은 곳이 적혀 있지 않다. */
    data object NoPlace : PlaceReading

    /** 파일이 없거나 깨졌다. */
    data object Unreadable : PlaceReading

    /** 권한이 없어 원본을 주지 않는다. 사진에 대해서는 아무것도 알 수 없다. */
    data object NotPermitted : PlaceReading
}
