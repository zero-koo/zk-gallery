package com.zerokoo.gallery.data.mediastore

import androidx.paging.PagingSource
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.StateFlow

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

    /**
     * 지금 보이는 사진들의 판. 두 번 물어 같으면 그 사이에 보이는 사진이 바뀌지 않았다.
     * 일부 허용처럼 MediaStore 의 세대 번호가 그대로여도 보이는 사진이 바뀔 수 있으면 null 이다.
     */
    suspend fun generationToken(): String?

    /** Slim sync projection for every non-trashed image, 격자의 순서([MediaStoreColumns.newestFirst])대로. 끝까지 읽지 못하면 null 이다. 빈 목록은 사진이 없다는 뜻이다. */
    suspend fun queryRowsForSync(): List<MediaStoreSyncRow>?

    /**
     * [ids] 가운데 기기에서 완전히 지워진 것이 확실한 id. 휴지통에 있거나 쓰는 중이거나
     * 빠진 저장소에 있는 사진은 넣지 않는다. 안 보이는 것과 지워진 것을 가릴 수 없으면 null 이다.
     */
    suspend fun queryDeletedIds(ids: Collection<Long>): Set<Long>?

    /** [markChanged] 를 부를 때마다 달라진다. 값에는 뜻이 없다. */
    val revision: StateFlow<Int>

    /** 보이는 사진이 바뀌었다고 알린다. [revision] 이 오르고, 지금까지 준 PagingSource 는 모두 새로 읽는다. */
    fun markChanged()

    /** Album detail filtered by bucket. */
    fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo>

    /** Trashed-only paging source for the Trash screen. */
    fun pagingSourceTrashed(): PagingSource<Int, Photo>

    /** Single-row fetch for the viewer. */
    suspend fun getById(id: Long): Photo?

    /** 휴지통에 있는 모든 사진의 id. 끝까지 읽지 못했으면 null 이다. */
    suspend fun queryTrashedIds(): List<Long>?
}
