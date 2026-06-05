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

    /**
     * Diffs MediaStore against photo_index and applies the difference.
     * MediaStore cursor walk runs OUTSIDE the Room transaction (holding the WAL
     * writer mutex during a 50k-row cursor walk would block readers).
     *
     * Returns true if the index changed.
     */
    suspend fun incrementalSync(): Boolean = mutex.withLock {
        // Fast-skip: if generation token matches what we last synced at, nothing changed
        val currentGen = source.currentGeneration()
        if (generationToken.last() == currentGen) {
            return@withLock false
        }

        val mediaRows = source.queryRowsForSync()
        val mediaById: Map<Long, MediaStoreSyncRow> = mediaRows.associateBy { it.mediaStoreId }
        val mediaIds: Set<Long> = mediaById.keys

        val changed = db.withTransaction {
            val indexById = photoIndexDao.rowsForSync().associateBy { it.mediaStoreId }

            val departed: List<Long> = (indexById.keys - mediaIds).toList()
            val arrivedOrMutated: List<MediaStoreSyncRow> = mediaRows.filter { row ->
                val existing = indexById[row.mediaStoreId]
                existing == null || existing.dateModified != row.dateModifiedUtc
            }

            if (departed.isEmpty() && arrivedOrMutated.isEmpty()) return@withTransaction false

            photoIndexDao.deleteByIds(departed)
            photoIndexDao.upsertAll(arrivedOrMutated.map { it.toEntity() })

            // Reapers — only needed when something departed.
            if (departed.isNotEmpty()) {
                val survivingIds = mediaIds.toList()
                favoriteDao.deleteOrphans(survivingIds)
                albumDao.deleteOrphanMembers(survivingIds)
                albumDao.nullOrphanCustomCovers(survivingIds)
            }
            true
        }

        generationToken.set(currentGen)
        changed
    }

    private fun MediaStoreSyncRow.toEntity(): PhotoIndexEntity = PhotoIndexEntity(
        mediaStoreId = mediaStoreId,
        dateTakenUtc = dateTakenUtc ?: dateModifiedUtc.takeIf { it > 0L },
        dateModified = dateModifiedUtc,
        bucketId = bucketId,
    )
}
