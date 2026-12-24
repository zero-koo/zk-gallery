package com.zerokoo.gallery.data.repository

import androidx.paging.PagingSource
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TrashQueryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val source = AndroidMediaStorePhotoSource(context)
    private val trash = TrashRepositoryImpl(source, AndroidPhotoMutations(context.contentResolver))
    private val uris = List(3) { MediaStoreTestHelper.insertTestJpeg() }
    private val trashed = uris.take(2).map { it.lastPathSegment!!.toLong() }
    private val kept = uris.last().lastPathSegment!!.toLong()

    @Before fun moveTwoToTrash() = uris.take(2).forEach { shell("content update --uri $it --bind is_trashed:i:1") }
    @After fun cleanup() = uris.forEach { shell("content delete --uri $it") }

    @Test
    fun trashed_photos_are_listed_with_the_day_they_expire() = runBlocking {
        val page = source.pagingSourceTrashed()
            .load(PagingSource.LoadParams.Refresh(key = null, loadSize = 60, placeholdersEnabled = false))
        val photos = page.shouldBeInstanceOf<PagingSource.LoadResult.Page<Int, com.zerokoo.gallery.data.model.Photo>>().data

        photos.map { it.mediaStoreId } shouldContainAll trashed
        photos.map { it.mediaStoreId } shouldNotContain kept
        photos.filter { it.mediaStoreId in trashed }.forEach {
            it.isTrashed shouldBe true
            it.expiresUtc.shouldNotBeNull()
        }
    }

    @Test
    fun empty_trash_covers_every_trashed_photo() = runBlocking {
        source.queryTrashedIds() shouldContainAll trashed
        source.queryTrashedIds() shouldNotContain kept
        trash.buildEmptyTrashRequests() shouldHaveSize 1
        Unit
    }
}
