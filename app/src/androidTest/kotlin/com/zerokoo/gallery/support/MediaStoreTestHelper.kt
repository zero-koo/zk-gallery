package com.zerokoo.gallery.support

import android.content.ContentResolver
import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.media.ExifInterface
import android.net.Uri
import android.provider.MediaStore
import androidx.core.graphics.createBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.OutputStream
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

object MediaStoreTestHelper {
    val resolver: ContentResolver
        get() = InstrumentationRegistry.getInstrumentation().context.contentResolver

    /**
     * Insert a red JPEG. Returns the inserted URI. Caller MUST clean up via [delete].
     * DATE_TAKEN 은 직접 쓸 수 없어 [takenAt] 을 EXIF 에 넣는다. 시간대가 없으면 MediaStore 가 비워 둔다.
     */
    fun insertTestJpeg(
        displayName: String = "zk_test_${System.nanoTime()}.jpg",
        takenAt: OffsetDateTime? = null,
        width: Int = 16,
        height: Int = 16,
    ): Uri {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/zk-gallery-tests/")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        val uri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("MediaStore.insert returned null")

        val bmp =
            createBitmap(width, height).apply {
                eraseColor(Color.RED)
            }
        resolver.openOutputStream(uri).use { os: OutputStream? ->
            requireNotNull(os) { "openOutputStream returned null" }
            bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
        }
        bmp.recycle()
        if (takenAt != null) {
            resolver.openFileDescriptor(uri, "rw")!!.use { file ->
                ExifInterface(file.fileDescriptor).run {
                    setAttribute(ExifInterface.TAG_DATETIME_ORIGINAL, takenAt.format(DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")))
                    setAttribute(ExifInterface.TAG_OFFSET_TIME_ORIGINAL, takenAt.format(DateTimeFormatter.ofPattern("xxx")))
                    saveAttributes()
                }
            }
        }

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
