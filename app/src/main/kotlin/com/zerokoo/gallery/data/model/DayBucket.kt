package com.zerokoo.gallery.data.model

import java.time.LocalDate

data class DayBucket(
    val date: LocalDate,
    val count: Int,
    val coverPhotoId: Long,
)
