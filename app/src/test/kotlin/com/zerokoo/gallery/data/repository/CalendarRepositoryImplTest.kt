package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime

@RunWith(AndroidJUnit4::class)
class CalendarRepositoryImplTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val zones = MutableStateFlow<ZoneId>(ZoneOffset.UTC)
    private val dateChanges = MutableSharedFlow<Unit>(replay = 1).apply { tryEmit(Unit) }
    private val hidden = MutableStateFlow(emptySet<Long>())
    private var now = Instant.parse("2026-06-15T12:00:00Z")
    private val time =
        object : TimeProvider {
            override fun nowUtcMillis() = now.toEpochMilli()

            override fun nowInstant() = now
        }
    private val repo: CalendarRepository by lazy {
        CalendarRepositoryImpl(rule.db.photoIndexDao(), time, zones, dateChanges, hidden)
    }

    @Test fun `날마다 장수와 가장 늦게 찍은 표지를 준다`() =
        runTest {
            takenAt("2026-06-04T00:00Z", "2026-06-04T01:00Z", "2026-06-05T00:00Z")

            val days = repo.daysFlow(YearMonth.of(2026, 6)).first()

            days.mapValues { (_, day) -> day.count to day.cover.mediaStoreId } shouldBe
                mapOf(LocalDate.of(2026, 6, 5) to (1 to 3L), LocalDate.of(2026, 6, 4) to (2 to 2L))
        }

    @Test fun `한국 시간 오전 8시에 찍은 사진은 그날에 들어간다`() =
        runTest {
            zones.value = ZoneId.of("Asia/Seoul")
            takenAt("2026-03-10T08:00+09:00[Asia/Seoul]", "2026-03-10T00:00+09:00[Asia/Seoul]", "2026-03-09T23:59+09:00[Asia/Seoul]")

            countsIn(YearMonth.of(2026, 3)) shouldBe mapOf(LocalDate.of(2026, 3, 9) to 1, LocalDate.of(2026, 3, 10) to 2)
        }

    @Test fun `서머타임이 바뀌는 날도 하루로 센다`() =
        runTest {
            zones.value = ZoneId.of("America/New_York")
            takenAt(
                "2026-03-08T00:30-05:00[America/New_York]",
                "2026-03-08T23:30-04:00[America/New_York]",
                "2026-03-09T00:30-04:00[America/New_York]",
            )

            countsIn(YearMonth.of(2026, 3)) shouldBe mapOf(LocalDate.of(2026, 3, 8) to 2, LocalDate.of(2026, 3, 9) to 1)
        }

    @Test fun `보는 중에 시간대가 바뀌면 날짜도 달의 끝도 그날의 사진도 따라 바뀐다`() =
        runTest {
            takenAt("2026-03-31T20:00Z")
            val march31 = LocalDate.of(2026, 3, 31)

            repo.daysFlow(YearMonth.of(2026, 3)).test {
                awaitItem().keys shouldBe setOf(march31)
                repo.photosFlow(march31).test {
                    awaitItem()
                        .months
                        .single()
                        .photos.size shouldBe 1
                    zones.value = ZoneId.of("Asia/Seoul")
                    awaitItem().months shouldBe emptyList()
                }
                awaitItem() shouldBe emptyMap()
            }
            countsIn(YearMonth.of(2026, 4)) shouldBe mapOf(LocalDate.of(2026, 4, 1) to 1)
        }

    @Test fun `날짜 칸의 장수와 표지는 어느 시간대에서나 그날의 격자와 같다`() =
        runTest {
            val start = Instant.parse("2025-10-01T00:00:00Z")
            val hours = 24 * 210L
            rule.db.photoIndexDao().upsertAll((0 until hours).map { photo(it + 1, start.plusSeconds(it * 3_600).toEpochMilli()) })
            val months = generateSequence(YearMonth.of(2025, 9)) { it.plusMonths(1) }.takeWhile { it <= YearMonth.of(2026, 5) }.toList()

            // 카이로는 자정에 서머타임이 바뀌고, 카트만두는 45분 어긋나 있다.
            listOf("Asia/Seoul", "America/New_York", "Africa/Cairo", "Asia/Kathmandu", "Pacific/Kiritimati").forEach { name ->
                zones.value = ZoneId.of(name)
                var seen = 0
                months.forEach { month ->
                    repo.daysFlow(month).first().forEach { (date, day) ->
                        val photos =
                            repo
                                .photosFlow(date)
                                .first()
                                .months
                                .single()
                                .photos
                        withClue("$name $date") {
                            photos.size shouldBe day.count
                            photos.first() shouldBe day.cover
                            photos.map { Instant.ofEpochMilli(it.dateTakenUtc!!).atZone(zones.value).toLocalDate() }.toSet() shouldBe
                                setOf(date)
                        }
                        seen += day.count
                    }
                }
                withClue(name) { seen shouldBe hours }
            }
        }

    @Test fun `서머타임이 자정을 지나 끝나 어제가 다시 와도 사진은 어제에 있다`() =
        runTest {
            zones.value = ZoneId.of("America/St_Johns")
            // 2009년 11월 1일 00:01 에 10월 31일 23:01 로 돌아갔다. 둘째 23:30 은 달이 바뀐 뒤의 시각이다.
            takenAt(
                "2009-10-31T23:30-02:30[America/St_Johns]",
                "2009-10-31T23:30-03:30[America/St_Johns]",
                "2009-11-01T00:30-03:30[America/St_Johns]",
            )
            val halloween = LocalDate.of(2009, 10, 31)

            countsIn(YearMonth.of(2009, 10)) shouldBe mapOf(halloween to 2)
            countsIn(YearMonth.of(2009, 11)) shouldBe mapOf(halloween.plusDays(1) to 1)
            repo
                .photosFlow(halloween)
                .first()
                .months
                .single()
                .photos
                .map { it.mediaStoreId } shouldBe listOf(2L, 1L)
            repo
                .photosFlow(halloween.plusDays(1))
                .first()
                .months
                .single()
                .photos
                .map { it.mediaStoreId } shouldBe listOf(3L)
        }

    @Test fun `이번 달부터 가장 오래된 사진의 달까지 사진이 없는 달도 준다`() =
        runTest {
            repo.monthsFlow().first() shouldBe listOf(YearMonth.of(2026, 6))

            takenAt("2026-02-01T00:00Z")

            repo.monthsFlow().first() shouldBe listOf(6, 5, 4, 3, 2).map { YearMonth.of(2026, it) }
        }

    @Test fun `앞날의 달은 사진이 있는 것만 맨 위에 준다`() =
        runTest {
            takenAt("2099-01-01T00:00Z", "2099-01-02T00:00Z", "2030-05-01T00:00Z", "2026-05-01T00:00Z")

            repo.monthsFlow().first() shouldBe
                listOf(YearMonth.of(2099, 1), YearMonth.of(2030, 5), YearMonth.of(2026, 6), YearMonth.of(2026, 5))
        }

    @Test fun `달의 끝에서는 기기의 시간대로 이번 달을 정한다`() =
        runTest {
            takenAt("2026-06-30T20:00Z")
            zones.value = ZoneId.of("Asia/Seoul")

            repo.monthsFlow().first() shouldBe listOf(YearMonth.of(2026, 7), YearMonth.of(2026, 6))
        }

    @Test fun `보는 중에 자정을 지나 달이 바뀌면 새 달을 맨 위에 준다`() =
        runTest {
            now = Instant.parse("2026-06-30T23:59:59Z")

            repo.monthsFlow().test {
                awaitItem() shouldBe listOf(YearMonth.of(2026, 6))
                takenAt("2026-06-30T00:00Z")

                now = Instant.parse("2026-07-01T00:00:00Z")
                dateChanges.emit(Unit)

                awaitItem() shouldBe listOf(YearMonth.of(2026, 7), YearMonth.of(2026, 6))
            }
        }

    @Test fun `오늘은 자정이 지나거나 시간대가 바뀌면 따라 바뀐다`() =
        runTest {
            repo.todayFlow().test {
                awaitItem() shouldBe LocalDate.of(2026, 6, 15)
                now = Instant.parse("2026-06-16T00:00:00Z")
                dateChanges.emit(Unit)
                awaitItem() shouldBe LocalDate.of(2026, 6, 16)
                zones.value = ZoneId.of("America/New_York")
                awaitItem() shouldBe LocalDate.of(2026, 6, 15)
            }
        }

    @Test fun `휴지통으로 보낸 사진은 색인이 맞춰지기 전에도 칸에서 빠진다`() =
        runTest {
            takenAt("2026-06-04T00:00Z", "2026-06-04T01:00Z", "2026-06-05T00:00Z")
            rule.db.photoIndexDao().upsertAll(listOf(photo(4L, null), photo(5L, null)))

            hidden.value = setOf(2L, 3L, 5L)

            repo.daysFlow(YearMonth.of(2026, 6)).first().mapValues { (_, day) -> day.count to day.cover.mediaStoreId } shouldBe
                mapOf(LocalDate.of(2026, 6, 4) to (1 to 1L))
            repo.dateUnknownFlow().first()?.run { count to cover.mediaStoreId } shouldBe (1 to 4L)

            hidden.value = setOf(4L, 5L)
            repo.dateUnknownFlow().first() shouldBe null
        }

    @Test fun `앞날의 달에 하나뿐인 사진을 휴지통으로 보내면 그 달도 바로 없어진다`() =
        runTest {
            takenAt("2030-05-01T00:00Z")
            hidden.value = setOf(1L)

            repo.monthsFlow().first() shouldBe listOf(YearMonth.of(2026, 6))
        }

    @Test fun `날짜를 모르는 사진은 1970년이 아니라 날짜 모름에 있다`() =
        runTest {
            repo.dateUnknownFlow().first() shouldBe null

            takenAt("2026-06-04T00:00Z")
            rule.db.photoIndexDao().upsertAll(listOf(photo(2L, null), photo(3L, null)))

            repo.monthsFlow().first() shouldBe listOf(YearMonth.of(2026, 6))
            repo.dateUnknownFlow().first()?.run { count to cover.mediaStoreId } shouldBe (2 to 3L)
            val unknown =
                repo
                    .photosFlow(null)
                    .first()
                    .months
                    .single()
            unknown.month shouldBe null
            unknown.photos shouldBe listOf(GridPhoto(3L, null, 1L), GridPhoto(2L, null, 1L))
        }

    private fun photo(
        id: Long,
        taken: Long?,
    ) = PhotoIndexEntity(id, taken, dateModified = 1L, bucketId = 10L)

    private suspend fun takenAt(vararg times: String) =
        rule.db.photoIndexDao().upsertAll(
            times.mapIndexed { i, time -> photo(i + 1L, ZonedDateTime.parse(time).toInstant().toEpochMilli()) },
        )

    private suspend fun countsIn(month: YearMonth) = repo.daysFlow(month).first().mapValues { it.value.count }
}
