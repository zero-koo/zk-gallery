package com.zerokoo.gallery.support

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import org.robolectric.Shadows.shadowOf

/** 창에 그린 점. Compose 의 `captureToImage` 는 Robolectric 에서 시간이 넘어 끝나지 않는다. */
fun Window.pixels(): Bitmap {
    val bitmap = Bitmap.createBitmap(decorView.width, decorView.height, Bitmap.Config.ARGB_8888)
    PixelCopy.request(this, bitmap, { check(it == PixelCopy.SUCCESS) { "화면을 읽지 못했다: $it" } }, Handler(Looper.getMainLooper()))
    shadowOf(Looper.getMainLooper()).idle()
    return bitmap
}
