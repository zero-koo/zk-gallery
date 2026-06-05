package com.zerokoo.gallery.data.mediastore

import androidx.paging.PagingSource
import com.zerokoo.gallery.data.model.Photo

/**
 * Read interface to Android's MediaStore for image rows.
 *
 * Write operations (trash/delete/restore) go through MediaStore's request APIs
 * (createTrashRequest, createDeleteRequest) which require an IntentSender flow;
 * those live in TrashRepository, not here.
 *
 * Implementations:
 *  - Production: AndroidMediaStorePhotoSource.
 *  - Tests:     FakeMediaStorePhotoSource.
 */
interface MediaStorePhotoSource {

    /** Current MediaStore generation token (API 30+); used by the indexer for fast-skip. */
    suspend fun currentGeneration(): Long

    /** Slim sync projection for every non-trashed image. */
    suspend fun queryRowsForSync(): List<MediaStoreSyncRow>

    /** PagingSource over the default grid: non-trashed, sorted by DATE_TAKEN/DATE_MODIFIED/_ID DESC. */
    fun pagingSource(): PagingSource<Int, Photo>

    /** Album detail filtered by bucket. */
    fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo>

    /** Trashed-only paging source for the Trash screen. */
    fun pagingSourceTrashed(): PagingSource<Int, Photo>

    /** Single-row fetch for the viewer. */
    suspend fun getById(id: Long): Photo?

    /** IDs of all currently-trashed photos. Used by TrashRepository.emptyTrash. */
    suspend fun queryTrashedIds(): List<Long>
}
