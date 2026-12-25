package com.zerokoo.gallery.data.model

/** [expiresUtc] 는 기기가 완전히 지울 때다. 모르면 null 이다. */
data class TrashedPhoto(
    val photo: GridPhoto,
    val expiresUtc: Long?,
)

/** 휴지통의 격자에 놓을 사진과, 사진마다 완전히 지워질 때. 때를 모르는 사진은 [expiresUtc] 에 없다. */
data class TrashedPhotos(
    val photos: PhotosByMonth,
    val expiresUtc: Map<Long, Long>,
)
