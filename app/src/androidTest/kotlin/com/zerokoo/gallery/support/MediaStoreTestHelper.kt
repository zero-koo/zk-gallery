package com.zerokoo.gallery.support

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import androidx.test.platform.app.InstrumentationRegistry
import java.io.OutputStream

object MediaStoreTestHelper {

    val resolver: ContentResolver
        get() = InstrumentationRegistry.getInstrumentation().context.contentResolver

    /** Insert a 16x16 red JPEG. Returns the inserted URI. Caller MUST clean up via [delete]. */
    fun insertTestJpeg(displayName: String = "zk_test_${System.nanoTime()}.jpg"): Uri {
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/zk-gallery-tests/")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("MediaStore.insert returned null")

        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        resolver.openOutputStream(uri).use { os: OutputStream? ->
            requireNotNull(os) { "openOutputStream returned null" }
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
        }
        bmp.recycle()

        // Flip IS_PENDING -> 0 so the row is visible to other queries
        values.clear()
        values.put(MediaStore.Images.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)

        return uri
    }

    fun delete(uri: Uri) {
        resolver.delete(uri, null, null)
    }
}
