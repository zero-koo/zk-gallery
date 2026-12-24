package com.zerokoo.gallery.data.repository

import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.time.Duration.Companion.seconds
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val favorites by lazy { FavoritesRepositoryImpl(rule.db.favoriteDao(), time) }
    private val zone = MutableStateFlow<ZoneId>(ZoneOffset.UTC)
    private val repo: PhotoRepository by lazy {
        PhotoRepositoryImpl(
            fakeSource, rule.db.favoriteDao(), time, zone, mutations = null, pagingConfig = PagingConfig(pageSize = 10),
        )
    }

    private fun at(time: String) = Instant.parse(time).toEpochMilli()
    private fun PhotosByMonth.ids() = months.associate { it.month to it.photos.map(GridPhoto::mediaStoreId) }

    @Test fun `달마다 최근 것부터 나누고, 앞날은 이번 달에, 날짜 모름은 맨 앞에 둔다`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, dateTakenUtc = at("2026-05-10T00:00:00Z")),
            photo(2L, dateTakenUtc = at("2026-05-20T00:00:00Z")),
            photo(3L, dateTakenUtc = at("2026-06-01T00:00:00Z")),
            photo(4L, dateTakenUtc = at("2099-01-01T00:00:00Z")),
            photo(5L, dateTakenUtc = at("2098-01-01T00:00:00Z")),
            photo(6L, dateTakenUtc = null),
            photo(7L, dateTakenUtc = at("2026-06-02T00:00:00Z"), isTrashed = true),
        ))

        val grid = repo.photosByMonthFlow().first()

        grid.ids().toList() shouldBe listOf(
            null to listOf(6L),
            YearMonth.of(2026, 6) to listOf(5L, 4L, 3L),
            YearMonth.of(2026, 5) to listOf(2L, 1L),
        )
        grid.months[1].photos[1].dateTakenUtc shouldBe at("2099-01-01T00:00:00Z")
    }

    @Test fun `기기의 시간대로 달을 나누고, 시간대가 바뀌면 다시 나눈다`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L, dateTakenUtc = at("2026-04-30T20:00:00Z"))))
        repo.photosByMonthFlow().test {
            awaitItem().ids() shouldBe mapOf(YearMonth.of(2026, 4) to listOf(1L))
            zone.value = ZoneId.of("Asia/Seoul")
            awaitItem().ids() shouldBe mapOf(YearMonth.of(2026, 5) to listOf(1L))
        }
    }

    @Test fun `사진이 바뀌면 다시 보내고, 그대로면 보내지 않는다`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        repo.photosByMonthFlow().test {
            awaitItem().ids().values.flatten() shouldBe listOf(1L)

            fakeSource.markChanged()
            expectNoEvents()

            fakeSource.add(photo(2L))
            fakeSource.markChanged()
            awaitItem().ids().values.flatten() shouldBe listOf(2L, 1L)
        }
    }

    @Test fun `MediaStore 가 답하지 못하면 답할 때까지 다시 묻는다`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        fakeSource.failsToAnswer = true
        repo.photosByMonthFlow().test(timeout = 5.seconds) {
            expectNoEvents()
            fakeSource.failsToAnswer = false
            awaitItem().ids().values.flatten() shouldBe listOf(1L)
        }
    }

    @Test fun `기기 앨범의 사진에 즐겨찾기를 붙인다`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
        favorites.add(2L)
        val snapshot = repo.pagingFlowForBucket(1L).asSnapshot { }
        snapshot.associate { it.mediaStoreId to it.isFavorite } shouldBe mapOf(1L to false, 2L to true, 3L to false)
    }

    @Test fun `getById returns null when missing`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        repo.getById(999L) shouldBe null
    }

    @Test fun `getById returns photo with isFavorite reflecting current state`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L)))
        favorites.add(1L)
        val p: Photo = repo.getById(1L)!!
        p.isFavorite shouldBe true
    }
}
