package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.PlacedPhoto

/** 만든 사진. 번호가 클수록 최근에 찍었고 하루에 한 장이다. */
fun placed(
    id: Long,
    latitude: Double,
    longitude: Double,
    dateTakenUtc: Long? = id * 86_400_000,
) = PlacedPhoto(id, latitude, longitude, dateTakenUtc, dateModifiedUtc = 0L)
