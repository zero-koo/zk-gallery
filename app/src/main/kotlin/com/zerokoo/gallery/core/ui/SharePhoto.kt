package com.zerokoo.gallery.core.ui

import android.content.ClipData
import android.content.Intent
import android.net.Uri

/**
 * 주소가 한 장에 320바이트쯤이고, 안드로이드는 받을 앱을 고르는 창에 512KB 까지만 건넨다. 넘으면 창이 말없이 뜨지 않는다.
 * 에뮬레이터(API 35)에서 1,079장은 받는 앱까지 갔고 1,695장은 가지 못했다.
 */
const val MAX_SHARED = 500

/** 받을 앱을 고르는 창. 받은 앱은 그 화면이 살아 있는 동안만 사진을 읽을 수 있다(ADR 0007). */
fun shareIntent(
    photo: Uri,
    mimeType: String?,
): Intent =
    chooser(
        Intent(Intent.ACTION_SEND).setType(mimeType ?: "image/*").putExtra(Intent.EXTRA_STREAM, photo),
        listOf(photo),
    )

/** 여러 장을 보낸다. 형식이 섞여 있을 수 있어 사진이라고만 알린다. [MAX_SHARED] 를 넘기지 않는다. */
fun shareIntent(photos: List<Uri>): Intent =
    chooser(
        Intent(Intent.ACTION_SEND_MULTIPLE).setType("image/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(photos)),
        photos,
    )

private fun chooser(
    send: Intent,
    photos: List<Uri>,
): Intent {
    // 읽기 권한은 ClipData 에 든 주소에 붙는다.
    send.clipData = ClipData.newRawUri(null, photos.first()).apply { photos.drop(1).forEach { addItem(ClipData.Item(it)) } }
    send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    return Intent.createChooser(send, null)
}
