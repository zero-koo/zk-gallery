package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val repo: CalendarRepository by lazy {
        CalendarRepositoryImpl(rule.db.photoIndexDao())
    }

    private fun dayStart(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun `dailyBucketsForMonth returns ordered list with counts and covers`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4),                1L, 10L),
            PhotoIndexEntity(2L, dayStart(2026, 6, 4) + 3_600_000L,   1L, 10L),
            PhotoIndexEntity(3L, dayStart(2026, 6, 5),                1L, 10L),
        ))
        val buckets = repo.dailyBucketsForMonth(YearMonth.of(2026, 6), ZoneOffset.UTC).first()
        buckets.map { it.date } shouldContainExactly listOf(LocalDate.of(2026, 6, 4), LocalDate.of(2026, 6, 5))
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.coverPhotoId shouldBe 2L
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.count shouldBe 2
    }

    @Test fun `dateUnknownCountFlow reports rows with null dateTakenUtc`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, null, 1L, 10L),
            PhotoIndexEntity(3L, null, 1L, 10L),
        ))
        repo.dateUnknownCountFlow().first() shouldBe 2
    }
}
