package com.zerokoo.gallery.data

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MediaStoreRoundTripTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val inserted = mutableListOf<Uri>()

    @After
    fun cleanup() {
        inserted.forEach(MediaStoreTestHelper::delete)
    }

    @Test
    fun inserted_jpeg_appears_in_queryRowsForSync() {
        runBlocking {
            val uri = MediaStoreTestHelper.insertTestJpeg()
            inserted.add(uri)
            val id = uri.lastPathSegment!!.toLong()

            val rows = source.queryRowsForSync()!!
            rows.map { it.mediaStoreId } shouldContain id
        }
    }

    @Test
    fun getById_returns_full_photo_for_inserted_jpeg() {
        runBlocking {
            val uri = MediaStoreTestHelper.insertTestJpeg(displayName = "zk_test_byid.jpg")
            inserted.add(uri)
            val id = uri.lastPathSegment!!.toLong()

            val photo = source.getById(id)
            photo.shouldNotBeNull()
            photo.displayName shouldBe "zk_test_byid.jpg"
            photo.mimeType shouldBe "image/jpeg"
            photo.dateModifiedUtc shouldBeGreaterThan 0L
        }
    }

    @Test
    fun generation_token_advances_after_insert() {
        runBlocking {
            val before = source.currentGeneration()
            val uri = MediaStoreTestHelper.insertTestJpeg()
            inserted.add(uri)
            val after = source.currentGeneration()
            after shouldBeGreaterThan before
        }
    }
}
