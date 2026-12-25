package com.zerokoo.gallery.data.mediastore

import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.OffsetDateTime

@RunWith(AndroidJUnit4::class)
class GridOrderTest {
    private val source = AndroidMediaStorePhotoSource(InstrumentationRegistry.getInstrumentation().targetContext)
    private val inserted = mutableListOf<Uri>()

    @After fun cleanup() = inserted.forEach(MediaStoreTestHelper::delete)

    @Test
    fun newest_first_and_undated_photos_sit_at_their_modified_time() =
        runBlocking<Unit> {
            val of2020 = insert(OffsetDateTime.parse("2020-05-01T12:00:00+09:00"))
            val undatedNow = insert(takenAt = null)
            val of2025 = insert(OffsetDateTime.parse("2025-05-01T12:00:00+09:00"))
            val of2023 = insert(OffsetDateTime.parse("2023-05-01T12:00:00+09:00"))

            loadGrid() shouldBe listOf(undatedNow, of2025, of2023, of2020)
        }

    @Test
    fun future_photos_count_as_now_and_keep_their_own_date() =
        runBlocking<Unit> {
            val of2099 = insert(OffsetDateTime.parse("2099-01-01T12:00:00+09:00"))
            val of2090 = insert(OffsetDateTime.parse("2090-01-01T12:00:00+09:00"))
            val of2025 = insert(OffsetDateTime.parse("2025-05-01T12:00:00+09:00"))

            // 둘 다 지금으로 보므로 나중에 들어온 것이 먼저다.
            loadGrid() shouldBe listOf(of2090, of2099, of2025)
            source.getById(of2099)?.dateTakenUtc shouldBe OffsetDateTime.parse("2099-01-01T12:00:00+09:00").toInstant().toEpochMilli()
        }

    @Test
    fun a_photo_taken_at_zero_sits_at_its_modified_time() =
        runBlocking<Unit> {
            val zero = insert(OffsetDateTime.parse("1970-01-01T00:00:00+00:00"))
            val of2025 = insert(OffsetDateTime.parse("2025-05-01T12:00:00+09:00"))

            loadGrid() shouldBe listOf(zero, of2025)
        }

    private fun insert(takenAt: OffsetDateTime?): Long {
        val uri = MediaStoreTestHelper.insertTestJpeg(takenAt = takenAt)
        inserted += uri
        return uri.lastPathSegment!!.toLong()
    }

    /** 이 테스트가 넣은 사진의 id 를 격자의 순서대로. */
    private suspend fun loadGrid(): List<Long> {
        val ids = inserted.map { it.lastPathSegment!!.toLong() }
        return source.queryRowsForSync()!!.map { it.mediaStoreId }.filter { it in ids }
    }
}
