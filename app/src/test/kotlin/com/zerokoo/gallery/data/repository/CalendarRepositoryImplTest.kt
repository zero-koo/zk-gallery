package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val zones = MutableStateFlow<ZoneId>(ZoneOffset.UTC)
    private val repo: CalendarRepository by lazy {
        CalendarRepositoryImpl(rule.db.photoIndexDao(), zones)
    }

    private fun dayStart(y: Int, m: Int, d: Int): Long =
        LocalDate.of(y, m, d).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test fun `dailyBucketsForMonth returns ordered list with counts and covers`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4),                1L, 10L),
            PhotoIndexEntity(2L, dayStart(2026, 6, 4) + 3_600_000L,   1L, 10L),
            PhotoIndexEntity(3L, dayStart(2026, 6, 5),                1L, 10L),
        ))
        val buckets = repo.dailyBucketsForMonth(YearMonth.of(2026, 6)).first()
        buckets.map { it.date } shouldContainExactly listOf(LocalDate.of(2026, 6, 4), LocalDate.of(2026, 6, 5))
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.coverPhotoId shouldBe 2L
        buckets.first { it.date == LocalDate.of(2026, 6, 4) }.count shouldBe 2
    }

    @Test fun `한국 시간 오전 8시에 찍은 사진은 그날에 들어간다`() = runTest {
        zones.value = ZoneId.of("Asia/Seoul")
        takenAt("2026-03-10T08:00+09:00[Asia/Seoul]", "2026-03-10T00:00+09:00[Asia/Seoul]", "2026-03-09T23:59+09:00[Asia/Seoul]")

        countsIn(YearMonth.of(2026, 3)) shouldBe mapOf(LocalDate.of(2026, 3, 9) to 1, LocalDate.of(2026, 3, 10) to 2)
    }

    @Test fun `서머타임이 바뀌는 날도 하루로 센다`() = runTest {
        zones.value = ZoneId.of("America/New_York")
        takenAt("2026-03-08T00:30-05:00[America/New_York]", "2026-03-08T23:30-04:00[America/New_York]", "2026-03-09T00:30-04:00[America/New_York]")

        countsIn(YearMonth.of(2026, 3)) shouldBe mapOf(LocalDate.of(2026, 3, 8) to 2, LocalDate.of(2026, 3, 9) to 1)
    }

    @Test fun `보는 중에 시간대가 바뀌면 날짜도 달의 끝도 따라 바뀐다`() = runTest {
        takenAt("2026-03-31T20:00Z")

        repo.dailyBucketsForMonth(YearMonth.of(2026, 3)).test {
            awaitItem().map { it.date } shouldBe listOf(LocalDate.of(2026, 3, 31))
            zones.value = ZoneId.of("Asia/Seoul")
            awaitItem() shouldBe emptyList()
        }
        countsIn(YearMonth.of(2026, 4)) shouldBe mapOf(LocalDate.of(2026, 4, 1) to 1)
    }

    private suspend fun takenAt(vararg times: String) = rule.db.photoIndexDao().upsertAll(
        times.mapIndexed { i, time -> PhotoIndexEntity(i + 1L, ZonedDateTime.parse(time).toInstant().toEpochMilli(), 1L, 10L) },
    )

    private suspend fun countsIn(month: YearMonth) = repo.dailyBucketsForMonth(month).first().associate { it.date to it.count }

    @Test fun `dateUnknownCountFlow reports rows with null dateTakenUtc`() = runTest {
        rule.db.photoIndexDao().upsertAll(listOf(
            PhotoIndexEntity(1L, dayStart(2026, 6, 4), 1L, 10L),
            PhotoIndexEntity(2L, null, 1L, 10L),
            PhotoIndexEntity(3L, null, 1L, 10L),
        ))
        repo.dateUnknownCountFlow().first() shouldBe 2
    }
}
