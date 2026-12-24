package com.zerokoo.gallery.core.ui

import android.content.ClipData
import android.content.Intent
import com.zerokoo.gallery.data.model.Photo

/** 받을 앱을 고르는 창. 받은 앱은 그 화면이 살아 있는 동안만 사진을 읽을 수 있다(ADR 0007). */
fun shareIntent(photo: Photo): Intent = Intent.createChooser(
    Intent(Intent.ACTION_SEND).apply {
        type = photo.mimeType ?: "image/*"
        putExtra(Intent.EXTRA_STREAM, photo.contentUri)
        // 읽기 권한은 ClipData 에 든 주소에 붙는다.
        clipData = ClipData.newRawUri(null, photo.contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    },
    null,
)
