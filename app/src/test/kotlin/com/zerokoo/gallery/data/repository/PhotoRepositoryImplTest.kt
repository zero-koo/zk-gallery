package com.zerokoo.gallery.data.repository

import androidx.paging.PagingConfig
import androidx.paging.testing.asSnapshot
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val favorites by lazy { FavoritesRepositoryImpl(rule.db.favoriteDao(), time) }
    private val repo: PhotoRepository by lazy {
        PhotoRepositoryImpl(
            fakeSource, rule.db.favoriteDao(), rule.db.photoIndexDao(), mutations = null, pagingConfig = PagingConfig(pageSize = 10),
        )
    }

    @Test fun `pagingFlow emits photos in descending date order`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(id = 1L, dateTakenUtc = 100L),
            photo(id = 2L, dateTakenUtc = 300L),
            photo(id = 3L, dateTakenUtc = 200L),
        ))
        val snapshot = repo.pagingFlow().asSnapshot { }
        snapshot.map { it.mediaStoreId } shouldContainExactly listOf(2L, 3L, 1L)
    }

    @Test fun `pagingFlow decorates each Photo with isFavorite`() = runTest {
        fakeSource.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
        favorites.add(2L)
        val snapshot = repo.pagingFlow().asSnapshot { }
        snapshot.first { it.mediaStoreId == 1L }.isFavorite shouldBe false
        snapshot.first { it.mediaStoreId == 2L }.isFavorite shouldBe true
        snapshot.first { it.mediaStoreId == 3L }.isFavorite shouldBe false
    }

    @Test fun `pagingFlow filters out trashed photos`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, isTrashed = false),
            photo(2L, isTrashed = true),
            photo(3L, isTrashed = false),
        ))
        val snapshot = repo.pagingFlow().asSnapshot { }
        snapshot.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 3L)
    }

    @Test fun `visible count follows MediaStore, not the index, and is counted again when the index changes`() = runTest {
        rule.db.photoIndexDao().upsertAll((1L..5L).map { PhotoIndexEntity(it, 1L, 1L, 1L) })
        fakeSource.setPhotos(listOf(photo(1L), photo(2L), photo(3L, isTrashed = true)))

        repo.visibleCountFlow().test {
            awaitItem() shouldBe 2

            fakeSource.delete(2L)
            rule.db.photoIndexDao().deleteByIds(listOf(2L))
            awaitItem() shouldBe 1
        }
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
