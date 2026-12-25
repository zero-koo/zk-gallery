package com.zerokoo.gallery.data.mediastore

import com.zerokoo.gallery.data.model.Place

/** 도, 분, 초. */
private const val PARTS = 3

/**
 * EXIF 의 `37/1,30/1,1500/100` 과 `N` 꼴에서 찍은 곳을 읽는다. 하나라도 없거나 틀리면 null 이다.
 * `ExifInterface.getLatLong` 은 소수점 아래를 버리는 Float 를 주고, 범위를 벗어난 값도 그대로 준다.
 */
internal fun exifPlace(
    latitude: String?,
    latitudeRef: String?,
    longitude: String?,
    longitudeRef: String?,
): Place? {
    return Place.of(
        latitude = degrees(latitude, latitudeRef, positive = "N", negative = "S") ?: return null,
        longitude = degrees(longitude, longitudeRef, positive = "E", negative = "W") ?: return null,
    )
}

private fun degrees(
    value: String?,
    ref: String?,
    positive: String,
    negative: String,
): Double? {
    val sign =
        when (ref?.trim()?.uppercase()) {
            positive -> 1.0
            negative -> -1.0
            else -> return null
        }
    val parts = value?.split(",")?.takeIf { it.size == PARTS } ?: return null
    val (degrees, minutes, seconds) = parts.map { rational(it) ?: return null }
    return sign * (degrees + minutes / 60 + seconds / 3600)
}

private fun rational(text: String): Double? {
    val parts = text.trim().split("/").map { it.toDoubleOrNull() ?: return null }
    val value =
        when (parts.size) {
            1 -> parts[0]
            2 -> parts[0] / parts[1]
            else -> return null
        }
    return value.takeIf { it.isFinite() && it >= 0.0 }
}
