package com.zerokoo.gallery.data.model

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import java.time.LocalDate
import java.time.ZoneId

/** 격자의 한 칸에 드는 만큼만 담은 사진. 나머지는 PhotoRepository.getById 로 읽는다. */
data class GridPhoto(
    val mediaStoreId: Long,
    /** 찍은 때. 없으면 고친 때이고, 둘 다 없으면 null 이다. */
    val dateTakenUtc: Long?,
    val dateModifiedUtc: Long,
)

fun photoUri(mediaStoreId: Long): Uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, mediaStoreId)

val GridPhoto.contentUri: Uri get() = photoUri(mediaStoreId)

/** 하루의 사진. 최근 것부터 놓인다. [date] 가 null 이면 「날짜 모름」이다. */
data class PhotoDay(
    val date: LocalDate?,
    val photos: List<GridPhoto>,
)

/** 볼 수 있는 모든 사진. 「날짜 모름」이 맨 앞이고 그 뒤로 최근 날부터다. 같은 날은 한 번만 나온다. [today] 는 날을 나눈 때의 오늘이다. */
data class PhotosByDay(
    val zone: ZoneId,
    val today: LocalDate,
    val days: List<PhotoDay>,
)

/** 남은 사진이 없는 날은 빠진다. */
fun PhotosByDay.filter(keep: (GridPhoto) -> Boolean): PhotosByDay =
    copy(days = days.map { it.copy(photos = it.photos.filter(keep)) }.filter { it.photos.isNotEmpty() })
