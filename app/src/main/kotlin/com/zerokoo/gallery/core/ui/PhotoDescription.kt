package com.zerokoo.gallery.core.ui

import android.content.res.Resources
import com.zerokoo.gallery.R
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 화면 낭독기가 사진마다 읽는 글. */
fun Resources.photoDescription(
    takenUtc: Long?,
    zone: ZoneId,
    dates: DateTimeFormatter,
): String =
    takenUtc?.let { getString(R.string.photo_taken_on, Instant.ofEpochMilli(it).atZone(zone).format(dates)) }
        ?: getString(R.string.photo_date_unknown)
