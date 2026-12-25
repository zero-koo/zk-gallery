package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByDay
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeSameInstanceAs
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds

@RunWith(AndroidJUnit4::class)
class PhotoRepositoryImplTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val favorites by lazy { FavoritesRepositoryImpl(rule.db.favoriteDao(), time) }
    private val zone = MutableStateFlow<ZoneId>(ZoneOffset.UTC)
    private val repo: PhotoRepository by lazy {
        PhotoRepositoryImpl(fakeSource, rule.db.favoriteDao(), time, zone)
    }

    private fun at(time: String) = Instant.parse(time).toEpochMilli()

    private fun PhotosByDay.ids() = days.associate { it.date to it.photos.map(GridPhoto::mediaStoreId) }

    @Test fun `날마다 최근 것부터 나누고, 앞날은 오늘에, 날짜 모름은 맨 앞에 둔다`() =
        runTest {
            fakeSource.setPhotos(
                listOf(
                    photo(1L, dateTakenUtc = at("2026-05-10T00:00:00Z")),
                    photo(2L, dateTakenUtc = at("2026-05-10T20:00:00Z")),
                    photo(3L, dateTakenUtc = at("2026-06-04T00:00:00Z")),
                    photo(4L, dateTakenUtc = at("2099-01-01T00:00:00Z")),
                    photo(5L, dateTakenUtc = at("2098-01-01T00:00:00Z")),
                    photo(6L, dateTakenUtc = null),
                    photo(7L, dateTakenUtc = at("2026-06-02T00:00:00Z"), isTrashed = true),
                ),
            )

            val grid = repo.photosByDayFlow().first()

            grid.ids().toList() shouldBe
                listOf(
                    null to listOf(6L),
                    LocalDate.of(2026, 6, 4) to listOf(5L, 4L, 3L),
                    LocalDate.of(2026, 5, 10) to listOf(2L, 1L),
                )
            grid.days[1].photos[1].dateTakenUtc shouldBe at("2099-01-01T00:00:00Z")
        }

    @Test fun `기기의 시간대로 날을 나누고, 시간대가 바뀌면 다시 나눈다`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L, dateTakenUtc = at("2026-04-30T20:00:00Z"))))
            repo.photosByDayFlow().test {
                awaitItem().ids() shouldBe mapOf(LocalDate.of(2026, 4, 30) to listOf(1L))
                zone.value = ZoneId.of("Asia/Seoul")
                awaitItem().ids() shouldBe mapOf(LocalDate.of(2026, 5, 1) to listOf(1L))
            }
        }

    @Test fun `보는 동안 날이 바뀌면 오늘도 바뀐다`() =
        runTest {
            var now = Instant.parse("2026-12-31T23:59:59Z")
            val clock =
                object : TimeProvider {
                    override fun nowUtcMillis() = now.toEpochMilli()

                    override fun nowInstant() = now
                }
            val eachDay = MutableSharedFlow<ZoneId>(replay = 1).apply { emit(ZoneOffset.UTC) }
            fakeSource.setPhotos(listOf(photo(1L)))
            PhotoRepositoryImpl(fakeSource, rule.db.favoriteDao(), clock, eachDay).photosByDayFlow().test {
                awaitItem().today shouldBe LocalDate.of(2026, 12, 31)
                now = now.plusSeconds(1)
                eachDay.emit(ZoneOffset.UTC)
                awaitItem().today shouldBe LocalDate.of(2027, 1, 1)
            }
        }

    @Test fun `날이 바뀔 때와 시계를 바꾸는 때에도 날짜대로 나눈다`() =
        runTest {
            val hour = 3_600_000L
            for (name in listOf(
                "UTC",
                "Asia/Seoul",
                "America/Havana",
                "America/Asuncion",
                "Africa/Cairo",
                "Australia/Lord_Howe",
                "Pacific/Apia",
            )) {
                val zone = ZoneId.of(name)
                val photos = (at("2010-01-01T00:00:00Z")..at("2013-01-01T00:00:00Z") step hour / 2).reversed().map { GridPhoto(it, it, 0L) }

                val byDay = photos.byDay(zone, nowUtcMillis = Long.MAX_VALUE)

                byDay.days.map { it.date to it.photos } shouldBe
                    photos.groupBy { Instant.ofEpochMilli(it.mediaStoreId).atZone(zone).toLocalDate() }.toList()
            }
        }

    @Test fun `전체 화면은 격자가 쥔 목록을 나눠 쓰고, 격자는 늘 새로 읽는다`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L)))
            val grid = repo.photosByDayFlow().first()
            repo.photosByDayFlow(reuse = true).first() shouldBeSameInstanceAs grid
            fakeSource.reads shouldBe 1

            // 격자가 돌아와 다시 읽은 것이 같으면 앞의 목록을 계속 쥐므로, 그것을 준다.
            repo.photosByDayFlow().first() shouldBeSameInstanceAs grid
            repo.photosByDayFlow(reuse = true).first() shouldBeSameInstanceAs grid
            fakeSource.reads shouldBe 2

            // 고른 사진만 허용했을 때처럼 알림 없이 바뀔 수 있다.
            fakeSource.add(photo(2L))
            repo
                .photosByDayFlow()
                .first()
                .ids()
                .values
                .flatten() shouldBe listOf(2L, 1L)
        }

    @Test fun `사진이나 시간대가 바뀐 뒤에는 나눠 쓰지 않는다`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L, dateTakenUtc = at("2026-04-30T20:00:00Z"))))
            val old = repo.photosByDayFlow().first()
            zone.value = ZoneId.of("Asia/Seoul")
            val moved = repo.photosByDayFlow(reuse = true).first()
            moved.ids() shouldBe mapOf(LocalDate.of(2026, 5, 1) to listOf(1L))

            fakeSource.delete(1L)
            fakeSource.markChanged()
            repo.photosByDayFlow(reuse = true).first().days shouldBe emptyList()
            // 쥐고 있어야 앞의 목록이 GC 로 사라져 통과하는 것이 아니다.
            listOf(old, moved).map { it.days.size } shouldBe listOf(1, 1)
        }

    @Test fun `사진이 바뀌면 다시 보내고, 그대로면 보내지 않는다`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L)))
            repo.photosByDayFlow().test {
                awaitItem().ids().values.flatten() shouldBe listOf(1L)

                fakeSource.markChanged()
                expectNoEvents()

                fakeSource.add(photo(2L))
                fakeSource.markChanged()
                awaitItem().ids().values.flatten() shouldBe listOf(2L, 1L)
            }
        }

    @Test fun `MediaStore 가 답하지 못하면 답할 때까지 다시 묻는다`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L)))
            fakeSource.failsToAnswer = true
            repo.photosByDayFlow().test(timeout = 5.seconds) {
                expectNoEvents()
                fakeSource.failsToAnswer = false
                awaitItem().ids().values.flatten() shouldBe listOf(1L)
            }
        }

    @Test fun `getById returns null when missing`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L)))
            repo.getById(999L) shouldBe null
        }

    @Test fun `getById returns photo with isFavorite reflecting current state`() =
        runTest {
            fakeSource.setPhotos(listOf(photo(1L)))
            favorites.add(1L)
            val p: Photo = repo.getById(1L)!!
            p.isFavorite shouldBe true
        }
}
