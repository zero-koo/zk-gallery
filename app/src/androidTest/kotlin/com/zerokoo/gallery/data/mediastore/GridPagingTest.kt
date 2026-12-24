package com.zerokoo.gallery.data.mediastore

import android.net.Uri
import androidx.paging.PagingSource.LoadParams
import androidx.paging.PagingSource.LoadResult
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.OffsetDateTime

@RunWith(AndroidJUnit4::class)
class GridPagingTest {

    private val source = AndroidMediaStorePhotoSource(InstrumentationRegistry.getInstrumentation().targetContext)
    private val inserted = mutableListOf<Uri>()

    @After fun cleanup() = inserted.forEach(MediaStoreTestHelper::delete)

    @Test
    fun newest_first_and_undated_photos_sit_at_their_modified_time() = runBlocking<Unit> {
        val of2020 = insert(OffsetDateTime.parse("2020-05-01T12:00:00+09:00"))
        val undatedNow = insert(takenAt = null)
        val of2025 = insert(OffsetDateTime.parse("2025-05-01T12:00:00+09:00"))
        val of2023 = insert(OffsetDateTime.parse("2023-05-01T12:00:00+09:00"))

        loadGrid(pageSize = 60) shouldBe listOf(undatedNow, of2025, of2023, of2020)
        loadGrid(pageSize = 1) shouldBe listOf(undatedNow, of2025, of2023, of2020)
    }

    private fun insert(takenAt: OffsetDateTime?): Long {
        val uri = MediaStoreTestHelper.insertTestJpeg(takenAt = takenAt)
        inserted += uri
        return uri.lastPathSegment!!.toLong()
    }

    /** 이 테스트가 넣은 사진의 id 를 격자의 순서대로. */
    private suspend fun loadGrid(pageSize: Int): List<Long> {
        val grid = source.pagingSource()
        val photos = mutableListOf<Photo>()
        var key: Int? = null
        do {
            val params: LoadParams<Int> = key?.let { LoadParams.Append<Int>(it, pageSize, false) } ?: LoadParams.Refresh<Int>(null, pageSize, false)
            val page = grid.load(params).shouldBeInstanceOf<LoadResult.Page<Int, Photo>>()
            photos += page.data
            key = page.nextKey
        } while (key != null)
        val ids = inserted.map { it.lastPathSegment!!.toLong() }
        return photos.map { it.mediaStoreId }.filter { it in ids }
    }
}
