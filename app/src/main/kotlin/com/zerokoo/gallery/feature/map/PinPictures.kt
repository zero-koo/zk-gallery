package com.zerokoo.gallery.feature.map

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.memory.MemoryCache
import coil3.request.ImageRequest
import coil3.toBitmap
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailSize
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.data.model.photoUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 핀의 모습을 정하는 것. 같으면 그림도 같다. */
data class PinLook(
    val photoId: Long,
    val modifiedUtc: Long,
    val count: Int,
    val selected: Boolean,
) {
    constructor(cluster: PlaceCluster, selected: Boolean) :
        this(cluster.cover.mediaStoreId, cluster.cover.dateModifiedUtc, cluster.count, selected)
}

/** 핀의 그림을 만들고 얼마간 쥐고 있는다. */
class PinPictures(
    private val context: Context,
    private val label: (count: Int) -> String,
) {
    private val loader: ImageLoader = SingletonImageLoader.get(context)
    private val painter = PinPainter(context)
    private val made = LruCache<PinLook, PinPicture>(KEPT)
    private val PinLook.thumbnail get() = Thumbnail(photoUri(photoId), modifiedUtc, ThumbnailSize.forCell(painter.photoPx(count, selected)))

    /** 썸네일을 읽지 않고 바로 줄 수 있는 그림. 사진이 아직 없으면 둘째 값이 거짓이다. */
    suspend fun now(look: PinLook): Pair<PinPicture, Boolean> {
        made[look]?.let { return it to true }
        val photo =
            loader.memoryCache
                ?.get(MemoryCache.Key(look.thumbnail.key))
                ?.image
                ?.toBitmap()
        return if (photo == null) paint(null, look) to false else keep(look, photo) to true
    }

    /** 썸네일을 읽어 그린다. 읽지 못하면 null. */
    suspend fun whole(look: PinLook): PinPicture? {
        val photo = loader.execute(ImageRequest.Builder(context).data(look.thumbnail).build()).image?.toBitmap() ?: return null
        return keep(look, photo)
    }

    private suspend fun keep(
        look: PinLook,
        photo: Bitmap,
    ) = paint(photo, look).also { made.put(look, it) }

    private suspend fun paint(
        photo: Bitmap?,
        look: PinLook,
    ): PinPicture =
        withContext(Dispatchers.Default) {
            // 메모리에 둔 썸네일은 GPU 에 있어 그대로는 그림에 그릴 수 없다.
            val readable = if (photo?.config == Bitmap.Config.HARDWARE) photo.copy(Bitmap.Config.ARGB_8888, false) else photo
            painter
                .paint(readable, look.count, if (look.count > 1) label(look.count) else null, look.selected)
                .also { if (readable !== photo) readable?.recycle() }
        }

    private companion object {
        /** 그림 하나가 400KB 쯤이다. 한 화면의 핀을 다 담는다. */
        const val KEPT = 48
    }
}
