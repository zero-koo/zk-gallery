package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexDaoTest {

    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.photoIndexDao()

    private fun dayStart(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun `upsertAll inserts rows`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dateTakenUtc = dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L),
            PhotoIndexEntity(2L, dateTakenUtc = dayStart(2026, 6, 5), dateModified = 1L, bucketId = 10L),
        ))
        dao.allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 2L)
    }

    @Test fun `upsert overwrites existing rows on PK collision`() = runTest {
        dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L)))
        dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 2L, bucketId = 11L)))
        val row = dao.rowsForSync().single()
        row.dateModified shouldBe 2L
    }

    @Test fun `deleteByIds removes rows`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, dayStart(2026, 6, 4), 1L, 10L),
        ))
        dao.deleteByIds(listOf(1L))
        dao.allIdsForSync() shouldContainExactly listOf(2L)
    }

    @Test fun `dailyBuckets aggregates by local day and returns ordered list`() = runTest {
        val d4early = dayStart(2026, 6, 4)
        val d4late  = d4early + 3600_000L
        val d5      = dayStart(2026, 6, 5)
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, d4early, 1L, 10L),
            PhotoIndexEntity(2L, d4late,  1L, 10L),
            PhotoIndexEntity(3L, d5,      1L, 10L),
            PhotoIndexEntity(4L, null,    1L, 10L),
        ))
        val month = dao.dailyBucketsForMonth(
            monthStartUtcMillis = dayStart(2026, 6, 1),
            monthEndUtcExclusiveMillis = dayStart(2026, 7, 1),
        ).first()

        month.map { it.dateUtcMillis } shouldContainExactly listOf(dayStart(2026, 6, 4), dayStart(2026, 6, 5))
        month.first { it.dateUtcMillis == dayStart(2026, 6, 4) }.coverMediaStoreId shouldBe 2L
        month.first { it.dateUtcMillis == dayStart(2026, 6, 4) }.count shouldBe 2
    }

    @Test fun `dateUnknownCount returns rows with null dateTakenUtc`() = runTest {
        dao.upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, null, 1L, 10L),
            PhotoIndexEntity(3L, null, 1L, 10L),
        ))
        dao.dateUnknownCount().first() shouldBe 2
    }
}
