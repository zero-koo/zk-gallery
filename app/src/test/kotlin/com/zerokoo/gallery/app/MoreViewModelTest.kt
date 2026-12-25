package com.zerokoo.gallery.app

import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.TrashRepositoryImpl
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
class MoreViewModelTest {
    @get:Rule val room = InMemoryRoomRule()

    @Test
    fun `a favorite in the trash is counted only in the trash`() =
        runBlocking<Unit> {
            val source = FakeMediaStorePhotoSource()
            source.setPhotos((1L..5L).map { photo(it, dateTakenUtc = it, isTrashed = it > 3, expiresUtc = if (it > 3) it else null) })
            val favorites = FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider)
            favorites.addAll(listOf(1L, 2L, 4L))
            val zones = flowOf(ZoneOffset.UTC)
            val more =
                MoreViewModel(
                    PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, zones),
                    favorites,
                    TrashRepositoryImpl(source, DefaultTimeProvider, zones, mutations = null),
                )

            withTimeout(5_000) { more.counts.first { it.isNotEmpty() } } shouldBe mapOf(MoreItem.Favorites to 2, MoreItem.Trash to 2)
        }
}
