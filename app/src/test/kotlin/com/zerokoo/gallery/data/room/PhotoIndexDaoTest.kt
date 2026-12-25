package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class PhotoIndexDaoTest {
    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.photoIndexDao()

    private fun dayStart(
        year: Int,
        month: Int,
        day: Int,
    ): Long =
        LocalDate
            .of(year, month, day)
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

    @Test fun `upsertAll inserts rows`() =
        runTest {
            dao.upsertAll(
                listOf(
                    PhotoIndexEntity(1L, dateTakenUtc = dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L),
                    PhotoIndexEntity(2L, dateTakenUtc = dayStart(2026, 6, 5), dateModified = 1L, bucketId = 10L),
                ),
            )
            dao.allIdsForSync() shouldContainExactlyInAnyOrder listOf(1L, 2L)
        }

    @Test fun `upsert overwrites existing rows on PK collision`() =
        runTest {
            dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 1L, bucketId = 10L)))
            dao.upsertAll(listOf(PhotoIndexEntity(1L, dayStart(2026, 6, 4), dateModified = 2L, bucketId = 11L)))
            val row = dao.rowsForSync().single()
            row.dateModified shouldBe 2L
        }

    @Test fun `deleteByIds removes rows`() =
        runTest {
            dao.upsertAll(
                listOf(
                    PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
                    PhotoIndexEntity(2L, dayStart(2026, 6, 4), 1L, 10L),
                ),
            )
            dao.deleteByIds(listOf(1L))
            dao.allIdsForSync() shouldContainExactly listOf(2L)
        }

    @Test fun `takenBetween 은 끝을 빼고 최근 것부터 준다`() =
        runTest {
            dao.upsertAll(
                listOf(
                    PhotoIndexEntity(1L, 99L, 1L, 10L),
                    PhotoIndexEntity(2L, 100L, 1L, 10L),
                    PhotoIndexEntity(3L, 199L, 1L, 10L),
                    PhotoIndexEntity(4L, 199L, 1L, 10L),
                    PhotoIndexEntity(5L, 200L, 1L, 10L),
                    PhotoIndexEntity(6L, null, 1L, 10L),
                ),
            )
            dao.takenBetween(100L, 200L).first().map { it.mediaStoreId } shouldContainExactly listOf(4L, 3L, 2L)
        }

    @Test fun `dateUnknown returns rows with null dateTakenUtc`() =
        runTest {
            dao.upsertAll(
                listOf(
                    PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
                    PhotoIndexEntity(2L, null, 1L, 10L),
                    PhotoIndexEntity(3L, null, 1L, 10L),
                ),
            )
            dao.dateUnknown().first().map { it.mediaStoreId } shouldContainExactly listOf(3L, 2L)
        }
}
