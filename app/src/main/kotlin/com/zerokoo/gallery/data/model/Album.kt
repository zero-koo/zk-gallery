package com.zerokoo.gallery.data.model

import androidx.annotation.Keep

/** 화면의 경로에 담겨 이름으로 되찾으므로, 줄이기에서 빠져야 한다. */
@Keep
enum class AlbumKind { System, Manual }

/** 앨범 하나를 가리킨다. [id] 는 [kind] 안에서만 겹치지 않는다. */
data class AlbumKey(
    val kind: AlbumKind,
    val id: Long,
)

/** 장수와 표지는 지금 볼 수 있는 사진만으로 센다. */
data class Album(
    val key: AlbumKey,
    /** 저장소의 맨 위에 놓인 사진처럼 폴더에 이름이 없으면 null. */
    val name: String?,
    /** 볼 수 있는 사진이 없으면 null. */
    val cover: GridPhoto?,
    val count: Int,
    /** 사용자가 고른 표지인지. */
    val hasChosenCover: Boolean = false,
    /** 앨범 화면의 띠에 놓을 사진. 고른 표지가 있으면 그것이 먼저이고 나머지는 최근 것부터다. [STRIP_PHOTOS] 장까지 있다. */
    val strip: List<GridPhoto>,
)

const val STRIP_PHOTOS = 4

/** [album] 이 null 이면 이제 없는 앨범이다. */
data class AlbumPhotos(
    val album: Album?,
    val photos: PhotosByMonth,
)
