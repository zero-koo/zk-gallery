package com.zerokoo.gallery.data.indexer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.dao.IndexSyncRow
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.flow.Flow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexerAtomicityTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile = java.io.File.createTempFile("gen", ".preferences_pb").apply { deleteOnExit() }
    private val token = GenerationToken(
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
        ) { tokenFile }
    )

    /** Wraps the real DAO and pauses on deleteByIds so a concurrent reader can sample mid-transaction. */
    private class PausingDao(
        private val real: PhotoIndexDao,
        private val pauseMillis: Long,
    ) : PhotoIndexDao {
        override suspend fun upsertAll(rows: List<PhotoIndexEntity>) = real.upsertAll(rows)
        override suspend fun deleteByIds(ids: List<Long>) {
            delay(pauseMillis)
            real.deleteByIds(ids)
        }
        override suspend fun rowsForSync(): List<IndexSyncRow> = real.rowsForSync()
        override suspend fun allIdsForSync(): List<Long> = real.allIdsForSync()
        override suspend fun count(): Int = real.count()
        override fun countFlow(): Flow<Int> = real.countFlow()
        override fun dateUnknownCount(): Flow<Int> = real.dateUnknownCount()
        override fun dailyBucketsForMonth(
            monthStartUtcMillis: Long,
            monthEndUtcExclusiveMillis: Long,
        ): Flow<List<com.zerokoo.gallery.data.room.dao.DayBucketRow>> =
            real.dailyBucketsForMonth(monthStartUtcMillis, monthEndUtcExclusiveMillis)
    }

    @Test
    fun `concurrent reader observes pre-sync or post-sync set, never mixed`() = runBlocking {
        val pausing = PausingDao(rule.db.photoIndexDao(), pauseMillis = 500L)
        val indexer = PhotoIndexer(
            source, rule.db, pausing, rule.db.favoriteDao(), rule.db.albumDao(), token, batchSize = 10,
        )

        // Initial state: 3 photos.
        source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
        indexer.populateIndex()

        // Mutate source: pre-sync IDs {1,2,3}; post-sync target {1,3,4}.
        source.delete(2L)
        source.add(photo(4L))

        val syncJob = async { indexer.incrementalSync() }

        // Sample mid-flight (after pause begins, before sync completes).
        delay(250L)
        val midSnapshot = rule.db.photoIndexDao().allIdsForSync().toSet()
        // Must be one of the two valid states — Room's transaction guarantees no half-state.
        val validStates = setOf(setOf(1L, 2L, 3L), setOf(1L, 3L, 4L))
        (midSnapshot in validStates) shouldBe true

        syncJob.await()

        rule.db.photoIndexDao().allIdsForSync().toSet() shouldBe setOf(1L, 3L, 4L)
        Unit
    }
}
