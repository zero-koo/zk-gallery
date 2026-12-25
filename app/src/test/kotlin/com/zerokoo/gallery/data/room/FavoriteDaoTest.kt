package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FavoriteDaoTest {
    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.favoriteDao()

    @Test fun `insert and query a single favorite`() =
        runTest {
            dao.insert(FavoriteEntity(mediaStoreId = 42L, addedAt = 1_000L))
            dao.isFavorite(42L).first() shouldBe true
            dao.isFavorite(99L).first() shouldBe false
        }

    @Test fun `flow emits the current set of favorites`() =
        runTest {
            dao.insert(FavoriteEntity(1L, 100L))
            dao.insert(FavoriteEntity(2L, 200L))
            val ids = dao.favoriteIdsFlow().first()
            ids shouldContainExactlyInAnyOrder listOf(1L, 2L)
        }

    @Test fun `delete by id removes the favorite`() =
        runTest {
            dao.insert(FavoriteEntity(1L, 100L))
            dao.deleteById(1L)
            dao.isFavorite(1L).first() shouldBe false
        }

    @Test fun `deleteByIds removes only the given favorites`() =
        runTest {
            dao.insert(FavoriteEntity(1L, 100L))
            dao.insert(FavoriteEntity(2L, 100L))
            dao.insert(FavoriteEntity(3L, 100L))
            dao.deleteByIds(listOf(2L))
            val ids = dao.favoriteIdsFlow().first()
            ids shouldContainExactlyInAnyOrder listOf(1L, 3L)
        }
}
