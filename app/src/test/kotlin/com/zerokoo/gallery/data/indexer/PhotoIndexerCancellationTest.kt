package com.zerokoo.gallery.data.indexer

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.dao.IndexSyncRow
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.booleans.shouldBeTrue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.withTimeoutOrNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexerCancellationTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile = java.io.File.createTempFile("gen", ".preferences_pb").apply { deleteOnExit() }
    private val token = GenerationToken(
        androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
            scope = TestScope(UnconfinedTestDispatcher()),
        ) { tokenFile }
    )

    private class SlowDao(private val real: PhotoIndexDao) : PhotoIndexDao {
        override suspend fun upsertAll(rows: List<PhotoIndexEntity>) = real.upsertAll(rows)
        override suspend fun deleteByIds(ids: List<Long>) = real.deleteByIds(ids)
        override suspend fun rowsForSync(): List<IndexSyncRow> {
            delay(1000L)
            return real.rowsForSync()
        }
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
    fun `cancellation mid-sync releases the mutex so a subsequent sync proceeds`() = runBlocking {
        val slow = SlowDao(rule.db.photoIndexDao())
        val indexer = PhotoIndexer(
            source, rule.db, slow, rule.db.favoriteDao(), rule.db.albumDao(), token, batchSize = 10,
        )

        source.setPhotos(listOf(photo(1L)))
        indexer.populateIndex()
        source.add(photo(2L))

        val first = async { indexer.incrementalSync() }
        delay(100L)
        first.cancel(CancellationException("test cancel"))

        val secondCompleted = withTimeoutOrNull(2000L) {
            indexer.incrementalSync()
        }
        (secondCompleted != null).shouldBeTrue()
        Unit
    }
}
