package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class TrashQueryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val trash =
        TrashRepositoryImpl(source, DefaultTimeProvider, flowOf(ZoneOffset.UTC), AndroidPhotoMutations(context.contentResolver))
    private val uris = List(3) { MediaStoreTestHelper.insertTestJpeg() }
    private val trashed = uris.take(2).map { it.lastPathSegment!!.toLong() }
    private val kept = uris.last().lastPathSegment!!.toLong()

    @Before fun moveTwoToTrash() = uris.take(2).forEach { shell("content update --uri $it --bind is_trashed:i:1") }

    @After fun cleanup() = uris.forEach { shell("content delete --uri $it") }

    @Test
    fun trashed_photos_are_listed_with_the_day_they_expire() =
        runBlocking<Unit> {
            val photos = source.queryTrashed().shouldNotBeNull().associate { it.photo.mediaStoreId to it.expiresUtc }

            photos.keys shouldContainAll trashed
            photos.keys shouldNotContain kept
            val now = System.currentTimeMillis()
            for (id in trashed) photos[id].shouldNotBeNull() shouldBeGreaterThan now
            trash.stillTrashed(trashed + kept) shouldBe trashed.toSet()
        }

    @Test
    fun the_system_can_be_asked_to_restore_or_delete_trashed_photos() =
        runBlocking<Unit> {
            trash.buildRestoreRequest(trashed).shouldNotBeNull()
            trash.buildDeletePermanentlyRequest(trashed).shouldNotBeNull()
        }
}
