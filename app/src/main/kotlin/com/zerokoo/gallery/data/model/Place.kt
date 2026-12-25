package com.zerokoo.gallery.data.model

import kotlin.math.abs

/** 찍은 곳. 사진 파일에 적힌 위도와 경도이고 단위는 도다. [of] 로만 만들어, 틀린 값이 색인에 들지 않는다. */
@ConsistentCopyVisibility
data class Place private constructor(
    val latitude: Double,
    val longitude: Double,
) {
    companion object {
        /**
         * 지구 위의 곳이 아니면 null 이다. 0, 0 도 null 이다. 권한 없이 읽었거나 위성을 잡지 못한 카메라가 적는 값이고,
         * 그곳은 바다 한가운데라 실제로 찍은 사진을 잃을 일이 거의 없다.
         */
        fun of(
            latitude: Double,
            longitude: Double,
        ): Place? =
            Place(latitude, longitude)
                .takeIf { abs(latitude) <= 90.0 && abs(longitude) <= 180.0 && !(latitude == 0.0 && longitude == 0.0) }
    }
}

/** 찍은 곳을 아는 사진. */
data class PlacedPhoto(
    val mediaStoreId: Long,
    val latitude: Double,
    val longitude: Double,
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
)

fun PlacedPhoto.toGridPhoto() = GridPhoto(mediaStoreId, dateTakenUtc, dateModifiedUtc)

/** 지도의 영역. 날짜 변경선을 걸치면 [west] 가 [east] 보다 크다. */
data class MapArea(
    val south: Double,
    val west: Double,
    val north: Double,
    val east: Double,
) {
    fun contains(
        latitude: Double,
        longitude: Double,
    ): Boolean =
        latitude in south..north &&
            if (west <= east) longitude in west..east else longitude >= west || longitude <= east
}
