package com.zerokoo.gallery.data

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Color
import android.provider.MediaStore
import androidx.core.graphics.createBitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.longs.shouldBeGreaterThan
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExternalProcessMutationTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val inserted = mutableListOf<android.net.Uri>()

    @After fun cleanup() {
        inserted.forEach(MediaStoreTestHelper::delete)
    }

    @Test
    fun in_place_dateModified_change_is_detected_in_sync_rows() {
        runBlocking {
            val uri = MediaStoreTestHelper.insertTestJpeg()
            inserted.add(uri)
            val id = uri.lastPathSegment!!.toLong()

            val before =
                source
                    .queryRowsForSync()!!
                    .single { it.mediaStoreId == id }
                    .photo.dateModifiedUtc

            // Re-write content bytes. MediaStore updates DATE_MODIFIED whenever the file data changes.
            // Open the output stream to flip IS_PENDING back to 1, overwrite content, then flip to 0.
            val flipPending = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 1) }
            context.contentResolver.update(uri, flipPending, null, null)
            val bmp =
                createBitmap(16, 16).apply {
                    eraseColor(Color.BLUE)
                }
            // Ensure at least 1 wall-clock second passes so DATE_MODIFIED (stored in seconds) ticks.
            delay(1200L)
            context.contentResolver.openOutputStream(uri)?.use { os ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 90, os)
            }
            bmp.recycle()
            val flipReady = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
            context.contentResolver.update(uri, flipReady, null, null)
            delay(200L)

            val after =
                source
                    .queryRowsForSync()!!
                    .single { it.mediaStoreId == id }
                    .photo.dateModifiedUtc
            after shouldBeGreaterThan before
        }
    }
}
