package com.zerokoo.gallery.data.indexer

import androidx.room.withTransaction
import com.zerokoo.gallery.core.common.traced
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.MAX_IDS_PER_QUERY
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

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

    private val _firstIndexPercent = MutableStateFlow<Int?>(null)

    /** 첫 색인을 만드는 동안 0 에서 100. 그 밖에는 null. */
    val firstIndexPercent: StateFlow<Int?> = _firstIndexPercent.asStateFlow()

    private val _rebuildPercent = MutableStateFlow<Int?>(null)

    /** [populateIndex] 를 하는 동안 0 에서 100. 그 밖에는 null. */
    val rebuildPercent: StateFlow<Int?> = _rebuildPercent.asStateFlow()

    suspend fun hasFirstIndex(): Boolean = generationToken.hasFirstIndex()

    /** 첫 색인을 끝낸 적이 없을 때만 [populateIndex] 를 한다. */
    suspend fun populateFirstIndex() =
        mutex.withLock {
            if (!hasFirstIndex()) traced("firstIndex") { populate(_firstIndexPercent) }
        }

    /** Re-populates the index from MediaStore in batches so partial progress is visible. Idempotent. */
    suspend fun populateIndex() = mutex.withLock { populate(_rebuildPercent) }

    private suspend fun populate(percent: MutableStateFlow<Int?>) {
        percent.value = 0
        try {
            val token = source.generationToken()
            val rows = source.queryRowsForSync() ?: throw IOException("MediaStore did not return every row")
            rows.chunked(batchSize).forEachIndexed { written, chunk ->
                percent.value = written * batchSize * 100 / rows.size
                db.withTransaction {
                    photoIndexDao.upsertAll(chunk.map { it.toEntity() })
                }
            }
            applyDifference(rows)
            finishSync(token, rows)
        } finally {
            percent.value = null
        }
    }

    /**
     * Diffs MediaStore against photo_index and applies the difference.
     * MediaStore cursor walk runs OUTSIDE the Room transaction (holding the WAL
     * writer mutex during a 50k-row cursor walk would block readers).
     *
     * Returns true if the index changed.
     */
    suspend fun incrementalSync(): Boolean =
        mutex.withLock {
            val token = source.generationToken()
            if (token != null && token == generationToken.last()) {
                return@withLock false
            }

            traced("sync") {
                val rows = source.queryRowsForSync() ?: return@traced false
                val changed = applyDifference(rows)
                finishSync(token, rows)
                changed
            }
        }

    private suspend fun applyDifference(mediaRows: List<MediaStoreSyncRow>): Boolean {
        val mediaIds = mediaRows.mapTo(HashSet()) { it.mediaStoreId }
        return db.withTransaction {
            val indexById = photoIndexDao.rowsForSync().associateBy { it.mediaStoreId }

            val departed: List<Long> = (indexById.keys - mediaIds).toList()
            val arrivedOrMutated = mediaRows.map { it.toEntity() }.filter { it != indexById[it.mediaStoreId] }

            if (departed.isEmpty() && arrivedOrMutated.isEmpty()) return@withTransaction false

            departed.chunked(MAX_IDS_PER_QUERY).forEach { ids ->
                photoIndexDao.deleteByIds(ids)
                db.photoPlaceDao().deleteByIds(ids)
            }
            photoIndexDao.upsertAll(arrivedOrMutated)
            true
        }
    }

    /** [readToken] 은 사진을 읽기 전의 판이다. 읽는 사이에 권한이나 저장소가 바뀌었으면 다음에 다시 맞춘다. */
    private suspend fun finishSync(
        readToken: String?,
        rows: List<MediaStoreSyncRow>,
    ) {
        // 권한이 없을 때도 빈 목록이 온다. 그것을 첫 색인으로 치면 허용한 뒤의 진행률이 보이지 않는다.
        if (rows.isNotEmpty() && !hasFirstIndex()) generationToken.finishFirstIndex()
        val orphansRemoved = removeOrphans()
        if (readToken == null || readToken != generationToken.last()) source.markChanged()
        generationToken.set(readToken.takeIf { orphansRemoved && it == source.generationToken() })
    }

    /**
     * 없는 사진을 즐겨찾기와 내 앨범, 태그에서 뺀다. 되돌릴 수 없으므로 색인에서 빠졌다는 것만으로는 빼지 않는다.
     * 휴지통에 있던 사진은 이미 색인에 없으니 색인이 그대로여도 확인한다. See docs/adr/0011.
     * 지워졌는지 가릴 수 없었으면 거짓이다.
     */
    private suspend fun removeOrphans(): Boolean {
        val referenced = (favoriteDao.allIds() + albumDao.referencedIds() + db.tagDao().referencedIds()).toSet()
        val orphans = source.queryDeletedIds(referenced) ?: return false
        db.withTransaction {
            orphans.chunked(MAX_IDS_PER_QUERY).forEach { ids ->
                favoriteDao.deleteByIds(ids)
                albumDao.removeFromAllAlbums(ids)
                albumDao.clearCustomCovers(ids)
                db.tagDao().removeFromAllTags(ids)
            }
        }
        return true
    }

    private fun MediaStoreSyncRow.toEntity(): PhotoIndexEntity =
        PhotoIndexEntity(
            mediaStoreId = mediaStoreId,
            dateTakenUtc = photo.dateTakenUtc,
            dateModified = photo.dateModifiedUtc,
            bucketId = bucketId,
        )
}
