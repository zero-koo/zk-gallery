package com.zerokoo.gallery.data.repository

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject

/** 다른 앱이 넘긴 주소가 가리키는 것. */
sealed interface OpenedPhoto {
    /** 이 앱이 볼 수 있는 기기의 사진. */
    data class OnDevice(
        val id: Long,
    ) : OpenedPhoto

    /** 부른 앱이 이 화면에만 잠깐 빌려준 사진. */
    data class Borrowed(
        val uri: Uri,
    ) : OpenedPhoto

    data object Unopenable : OpenedPhoto
}

/** 다른 앱이 넘긴 주소를 가려낸다. 주소는 믿을 수 없다. See docs/adr/0028. */
class OpenedPhotos
    @Inject
    constructor(
        @param:ApplicationContext private val context: Context,
        private val photos: PhotoRepository,
    ) {
        suspend fun find(uri: Uri): OpenedPhoto =
            withContext(Dispatchers.IO) {
                val id = if (isOwn(uri)) null else uri.mediaStoreId() ?: mediaUriOf(uri)?.mediaStoreId()
                when {
                    isOwn(uri) -> OpenedPhoto.Unopenable
                    id != null && photos.getById(id) != null -> OpenedPhoto.OnDevice(id)
                    else -> OpenedPhoto.Borrowed(uri)
                }
            }

        /** 이 앱의 자리는 이 앱에게 늘 열려 있어, 권한이 막아 주지 않는다. 이름 앞에 `0@` 처럼 사용자 번호를 붙여도 같은 곳이다. */
        private fun isOwn(uri: Uri): Boolean {
            val authority = uri.authority.orEmpty().substringAfterLast('@')
            return context.packageManager.resolveContentProvider(authority, 0)?.packageName == context.packageName
        }

        /** 파일 앱은 같은 사진을 자기 주소로 넘긴다. MediaStore 의 사진이 아니면 null. */
        private fun mediaUriOf(uri: Uri): Uri? =
            if (DocumentsContract.isDocumentUri(context, uri)) {
                try {
                    MediaStore.getMediaUri(context, uri)
                } catch (_: IllegalArgumentException) {
                    null
                } catch (_: SecurityException) {
                    null
                }
            } else {
                null
            }
    }

/** `internal` 의 번호는 다른 목록의 것이고, 사용자 번호가 붙은 주소는 다른 사용자의 것이다. 사진 선택기의 주소도 MediaStore 를 쓰지만 모양이 다르다. */
private fun Uri.mediaStoreId(): Long? =
    if (authority == MediaStore.AUTHORITY) {
        ON_DEVICE.matchEntire(encodedPath.orEmpty())?.run { groupValues[1].toLongOrNull() }
    } else {
        null
    }

private val ON_DEVICE = Regex("""/(?!internal/)[^/]+/(?:images/media|file)/(\d+)""")
