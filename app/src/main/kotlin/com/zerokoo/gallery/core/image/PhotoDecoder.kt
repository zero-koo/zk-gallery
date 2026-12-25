package com.zerokoo.gallery.core.image

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.flow.Flow

/** 통째로 읽어 줄인 사진. [source] 는 돌린 뒤의 원본 크기다. */
class WholePhoto(
    val bitmap: Bitmap,
    val source: IntSize,
)

/** 화면에 보이는 곳. [area] 는 사진 전체를 1로 본 자리이고 [screen] 은 그것이 차지하는 화면의 크기다. */
data class VisiblePart(
    val area: Rect,
    val screen: IntSize,
)

/** 사진의 일부만 원본에서 읽은 것. [area] 는 사진 전체를 1로 본 자리다. */
class PhotoPart(
    val bitmap: Bitmap,
    val area: Rect,
)

/** 전체 화면의 사진을 읽는다. 읽지 못하면 IOException 을 던진다. */
interface PhotoDecoder {
    /** 기기가 만들어 둔 작은 그림. 원본보다 훨씬 빨리 나온다. 없으면 null. */
    suspend fun preview(uri: Uri): Bitmap?

    /** [bounds] 안에 들게 줄인 사진. 키우지는 않는다. 메모리를 아끼려고 [bounds] 보다 조금 작게 읽기도 한다. */
    suspend fun whole(
        uri: Uri,
        bounds: IntSize,
    ): WholePhoto

    /** [visible] 이 멈출 때마다 그곳만 읽는다. 일부만 읽을 수 없는 형식이면 아무것도 주지 않는다. */
    fun parts(
        uri: Uri,
        visible: Flow<VisiblePart>,
    ): Flow<PhotoPart>
}
