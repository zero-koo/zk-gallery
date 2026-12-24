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

    /**
     * 기기의 모든 사진이 보이는지. 전체 허용이 아니거나, 얼마 전까지 있던 저장소가 빠져 있으면 거짓이다.
     * 거짓이면 보이는 사진이 세대 번호와 상관없이 바뀔 수 있다.
     */
    suspend fun seesEveryPhoto(): Boolean

    /** Slim sync projection for every non-trashed image. 끝까지 읽지 못하면 null 이다. 빈 목록은 사진이 없다는 뜻이다. */
    suspend fun queryRowsForSync(): List<MediaStoreSyncRow>?

    /**
     * [ids] 가운데 기기에서 완전히 지워진 것이 확실한 id. 휴지통에 있거나 쓰는 중인 사진은 넣지 않고,
     * 안 보이는 것과 지워진 것을 가릴 수 없으면 비어 있다.
     */
    suspend fun queryDeletedIds(ids: Collection<Long>): Set<Long>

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
