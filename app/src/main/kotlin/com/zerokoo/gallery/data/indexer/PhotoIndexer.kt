package com.zerokoo.gallery.data.indexer

import androidx.room.withTransaction
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class PhotoIndexer(
    private val source: MediaStorePhotoSource,
    private val db: AppDatabase,
    private val photoIndexDao: PhotoIndexDao,
    private val favoriteDao: FavoriteDao,
    private val albumDao: AlbumDao,
    private val generationToken: GenerationToken,
    private val batchSize: Int = 500,
) {
    private val mutex = Mutex()

    /** Wipes and re-populates the index from MediaStore. Idempotent. */
    suspend fun populateIndex(): Unit = mutex.withLock {
        val rows = source.queryRowsForSync()
        rows.chunked(batchSize).forEach { chunk ->
            db.withTransaction {
                photoIndexDao.upsertAll(chunk.map { it.toEntity() })
            }
        }
        generationToken.set(source.currentGeneration())
    }

    private fun MediaStoreSyncRow.toEntity(): PhotoIndexEntity = PhotoIndexEntity(
        mediaStoreId = mediaStoreId,
        dateTakenUtc = dateTakenUtc ?: dateModifiedUtc.takeIf { it > 0L },
        dateModified = dateModifiedUtc,
        bucketId = bucketId,
    )
}
