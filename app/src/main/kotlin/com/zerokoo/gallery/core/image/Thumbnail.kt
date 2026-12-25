package com.zerokoo.gallery.core.image

import android.content.Context
import android.net.Uri
import coil3.ImageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest

/** 썸네일의 한 변. 칸의 크기마다 따로 만들면 열 수를 바꿀 때마다 다시 만들어야 하므로 몇 가지로 묶는다. */
enum class ThumbnailSize(
    val px: Int,
) {
    Small(192),
    Medium(384),
    Large(768),
    ExtraLarge(1152),
    ;

    companion object {
        /** 칸보다 이만큼까지 작은 것은 늘려도 티가 나지 않는다. */
        private const val STRETCHES_WELL = 0.85f

        fun forCell(cellPx: Int): ThumbnailSize = entries.firstOrNull { it.px >= cellPx * STRETCHES_WELL } ?: ExtraLarge
    }
}

/** 정사각형으로 자른 사진. [modifiedUtc] 가 달라지면 다른 썸네일이라, 고친 사진의 옛 그림이 남지 않는다. */
data class Thumbnail(
    val uri: Uri,
    val modifiedUtc: Long,
    val size: ThumbnailSize,
) {
    val key: String get() = "$uri $modifiedUtc ${size.px}"
}

/** 메모리에 있는 것 가운데 가장 작은 것. 없으면 기기가 만들어 둔 것으로 채울 수 있는 가장 작은 크기다. 기기의 썸네일이 있으면 원본을 읽지 않는다. */
fun thumbnailAtHand(
    loader: ImageLoader,
    uri: Uri,
    modifiedUtc: Long,
): Thumbnail {
    val sizes = ThumbnailSize.entries.map { Thumbnail(uri, modifiedUtc, it) }
    return sizes.firstOrNull { loader.memoryCache?.get(MemoryCache.Key(it.key)) != null } ?: sizes.first()
}

/** 메모리에 다른 크기가 있으면 읽는 동안 그것을 보여 준다. 열 수를 바꿀 때 칸이 비지 않는다. */
fun thumbnailRequest(
    context: Context,
    loader: ImageLoader,
    thumbnail: Thumbnail,
): ImageRequest {
    val shown =
        ThumbnailSize.entries.map { MemoryCache.Key(thumbnail.copy(size = it).key) }.lastOrNull { loader.memoryCache?.get(it) != null }
    return ImageRequest
        .Builder(context)
        .data(thumbnail)
        .placeholderMemoryCacheKey(shown)
        .build()
}
