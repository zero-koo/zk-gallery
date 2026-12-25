package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class FavoritesRepositoryImplTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val repo: FavoritesRepository by lazy {
        FavoritesRepositoryImpl(rule.db.favoriteDao(), time)
    }

    @Test fun `toggle adds when absent, removes when present`() =
        runTest {
            repo.favoriteIdsFlow().first() shouldBe emptySet()
            repo.toggle(1L)
            repo.favoriteIdsFlow().first() shouldBe setOf(1L)
            repo.toggle(1L)
            repo.favoriteIdsFlow().first() shouldBe emptySet()
        }

    @Test fun `add is idempotent`() =
        runTest {
            repo.add(42L)
            repo.add(42L)
            repo.favoriteIdsFlow().first() shouldBe setOf(42L)
        }

    @Test fun `thousands are added and removed at once, and one that has a star keeps its place`() =
        runTest {
            repo.add(1L)
            val later =
                FavoritesRepositoryImpl(
                    rule.db.favoriteDao(),
                    FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-05T00:00:00Z"), ZoneOffset.UTC)),
                )
            later.addAll((1L..40_000L).toSet())
            repo.favoriteIdsFlow().first().run { size to last() } shouldBe (40_000 to 1L)

            repo.removeAll((2L..40_000L).toSet())
            repo.favoriteIdsFlow().first() shouldBe setOf(1L)
        }

    @Test fun `isFavoriteFlow reflects current state`() =
        runTest {
            repo.isFavoriteFlow(7L).first() shouldBe false
            repo.add(7L)
            repo.isFavoriteFlow(7L).first() shouldBe true
            repo.remove(7L)
            repo.isFavoriteFlow(7L).first() shouldBe false
        }

    @Test fun `favoriteIdsFlow returns multiple ids`() =
        runTest {
            repo.add(1L)
            repo.add(2L)
            repo.add(3L)
            repo.favoriteIdsFlow().first() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
        }
}
