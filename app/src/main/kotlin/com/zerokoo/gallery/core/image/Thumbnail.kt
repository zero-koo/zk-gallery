package com.zerokoo.gallery.core.image

import android.net.Uri

/** 썸네일의 한 변. 칸의 크기마다 따로 만들면 열 수를 바꿀 때마다 다시 만들어야 하므로 몇 가지로 묶는다. */
enum class ThumbnailSize(val px: Int) {
    Small(192),
    Medium(384),
    Large(768),
    ExtraLarge(1152);

    companion object {
        /** 칸보다 조금 작은 것은 늘려도 티가 나지 않는다. */
        fun forCell(cellPx: Int): ThumbnailSize = entries.firstOrNull { it.px >= cellPx * 0.85f } ?: ExtraLarge
    }
}

/** 정사각형으로 자른 사진. [modifiedUtc] 가 달라지면 다른 썸네일이라, 고친 사진의 옛 그림이 남지 않는다. */
data class Thumbnail(val uri: Uri, val modifiedUtc: Long, val size: ThumbnailSize) {
    val key: String get() = "$uri $modifiedUtc ${size.px}"
}
