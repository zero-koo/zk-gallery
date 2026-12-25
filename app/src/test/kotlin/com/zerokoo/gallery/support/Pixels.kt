package com.zerokoo.gallery.support

import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.core.graphics.createBitmap
import org.robolectric.Shadows.shadowOf

/** 창에 그린 점. Compose 의 `captureToImage` 는 Robolectric 에서 시간이 넘어 끝나지 않는다. */
fun Window.pixels(): Bitmap {
    val bitmap = createBitmap(decorView.width, decorView.height)
    PixelCopy.request(this, bitmap, { check(it == PixelCopy.SUCCESS) { "화면을 읽지 못했다: $it" } }, Handler(Looper.getMainLooper()))
    shadowOf(Looper.getMainLooper()).idle()
    return bitmap
}

private val levels = listOf(0f, 0.5f, 1f)

/** 사진에 나올 만한 색을 고루 고른 것. */
val photoColors = levels.flatMap { red -> levels.flatMap { green -> levels.map { blue -> Color(red, green, blue) } } }

fun Color.contrastWith(other: Color): Double {
    val (dark, light) = listOf(luminance(), other.luminance()).sorted()
    return (light + 0.05) / (dark + 0.05)
}
