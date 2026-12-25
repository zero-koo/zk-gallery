package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.mediastore.PlaceReader
import com.zerokoo.gallery.data.mediastore.PlaceReading
import com.zerokoo.gallery.data.model.Place

/** 적어 두지 않은 사진은 찍은 곳이 없는 사진이다. */
class FakePlaceReader : PlaceReader {
    var permitted = true
    val answers = mutableMapOf<Long, PlaceReading>()

    /** 읽은 차례대로. */
    val asked = mutableListOf<Long>()

    /** 사진마다 읽기 바로 앞에 부른다. */
    var beforeRead: suspend (Long) -> Unit = {}

    override fun isPermitted() = permitted

    override suspend fun read(mediaStoreId: Long): PlaceReading {
        beforeRead(mediaStoreId)
        if (!permitted) return PlaceReading.NotPermitted
        asked += mediaStoreId
        return answers[mediaStoreId] ?: PlaceReading.NoPlace
    }

    fun place(
        id: Long,
        latitude: Double,
        longitude: Double,
    ) {
        answers[id] = PlaceReading.Found(checkNotNull(Place.of(latitude, longitude)))
    }
}
