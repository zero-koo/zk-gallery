package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class TrashRepositoryImplTest {
    private val source = FakeMediaStorePhotoSource()
    private val now = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-28T12:00:00Z"), ZoneOffset.UTC))
    private val repo = TrashRepositoryImpl(source, now, flowOf(ZoneOffset.UTC), mutations = null)

    private fun at(time: String) = Instant.parse(time).toEpochMilli()

    @Test fun `휴지통의 사진만 최근 것부터 날로 나누고, 지워질 때를 아는 것만 함께 준다`() =
        runTest {
            source.setPhotos(
                listOf(
                    photo(1L, at("2026-05-01T00:00:00Z"), isTrashed = true, expiresUtc = 100L),
                    photo(2L, at("2026-06-01T00:00:00Z"), isTrashed = true),
                    photo(3L, at("2026-06-02T00:00:00Z")),
                    photo(4L, at("2026-06-03T00:00:00Z"), isTrashed = true, expiresUtc = 400L),
                ),
            )
            val (photos, expiresUtc) = repo.photosFlow().first()
            photos.days.map { m -> m.date to m.photos.map { it.mediaStoreId } } shouldBe
                listOf(
                    LocalDate.of(2026, 6, 3) to listOf(4L),
                    LocalDate.of(2026, 6, 1) to listOf(2L),
                    LocalDate.of(2026, 5, 1) to listOf(1L),
                )
            expiresUtc shouldBe mapOf(1L to 100L, 4L to 400L)
        }

    @Test fun `읽지 못하면 비었다고 하지 않는다`() =
        runTest {
            source.setPhotos(listOf(photo(1L, isTrashed = true)))
            source.failsToAnswer = true
            shouldThrow<IOException> { repo.stillTrashed(listOf(1L)) }
        }

    @Test fun `물은 것 가운데 지금 휴지통에 있는 것만 답한다`() =
        runTest {
            source.setPhotos(listOf(photo(1L, isTrashed = true), photo(2L), photo(3L, isTrashed = true)))
            repo.stillTrashed(listOf(1L, 2L, 9L)) shouldBe setOf(1L)
            repo.deletedAmong(listOf(1L, 2L, 9L)) shouldBe setOf(9L)
        }
}
