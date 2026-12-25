package com.zerokoo.gallery.data.indexer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class PhotoIndexerCoalescingTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val token =
        GenerationToken(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
            ) { tokenFile },
        )

    private class CountingDao(
        private val real: PhotoIndexDao,
        val upsertCalls: AtomicInteger = AtomicInteger(0),
    ) : PhotoIndexDao by real {
        override suspend fun upsertAll(rows: List<PhotoIndexEntity>) {
            upsertCalls.incrementAndGet()
            real.upsertAll(rows)
        }
    }

    @Test
    fun `two concurrent incrementalSync calls only run one upsertAll`() =
        runBlocking<Unit> {
            val counting = CountingDao(rule.db.photoIndexDao())
            val indexer =
                PhotoIndexer(
                    source,
                    db = rule.db,
                    photoIndexDao = counting,
                    favoriteDao = rule.db.favoriteDao(),
                    albumDao = rule.db.albumDao(),
                    generationToken = token,
                    batchSize = 10,
                )

            source.setPhotos(listOf(photo(1L)))
            indexer.populateIndex()
            val populateCount = counting.upsertCalls.get()

            source.add(photo(2L))
            val a = async { indexer.incrementalSync() }
            val b = async { indexer.incrementalSync() }
            awaitAll(a, b)

            // Exactly one of them does the work; the other returns false via fast-skip.
            val delta = counting.upsertCalls.get() - populateCount
            delta shouldBe 1
        }
}
