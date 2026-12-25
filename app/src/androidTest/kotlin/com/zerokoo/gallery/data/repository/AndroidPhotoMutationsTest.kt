package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AndroidPhotoMutationsTest {
    private val resolver = InstrumentationRegistry.getInstrumentation().targetContext.contentResolver
    private val mutations = AndroidPhotoMutations(resolver)
    private val inserted = mutableListOf<android.net.Uri>()

    @After fun cleanup() {
        inserted.forEach(MediaStoreTestHelper::delete)
    }

    @Test
    fun buildTrashRequest_returns_an_IntentSender_for_real_ids() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val id = uri.lastPathSegment!!.toLong()
        val sender = mutations.buildTrashRequest(listOf(id))
        sender.shouldNotBeNull()
    }

    @Test
    fun buildRestoreRequest_returns_an_IntentSender() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val sender = mutations.buildRestoreRequest(listOf(uri.lastPathSegment!!.toLong()))
        sender.shouldNotBeNull()
    }

    @Test
    fun buildDeletePermanentlyRequest_returns_an_IntentSender() {
        val uri = MediaStoreTestHelper.insertTestJpeg()
        inserted.add(uri)
        val sender = mutations.buildDeletePermanentlyRequest(listOf(uri.lastPathSegment!!.toLong()))
        sender.shouldNotBeNull()
    }
}
