package com.zerokoo.gallery.support

import androidx.paging.PagingSource
import com.zerokoo.gallery.data.mediastore.LivePagingSources
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.mediastore.OffsetPagingSource
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.TrashedPhoto
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory MediaStorePhotoSource for unit tests.
 *
 * Holds a mutable list of Photos. Mutate via [setPhotos], [add], [delete], [mutate].
 * `generationToken()` changes on every mutation — matches the production behavior
 * where MediaStore's generation increments on any write.
 */
class FakeMediaStorePhotoSource : MediaStorePhotoSource {

    private val photos = MutableStateFlow<List<Photo>>(emptyList())
    private val generation = MutableStateFlow(0L)

    fun setPhotos(list: List<Photo>) { photos.value = list; generation.value++ }
    fun add(p: Photo) { photos.value = photos.value + p; generation.value++ }
    fun delete(id: Long) { photos.value = photos.value.filterNot { it.mediaStoreId == id }; generation.value++ }
    fun mutate(id: Long, transform: (Photo) -> Photo) {
        photos.value = photos.value.map { if (it.mediaStoreId == id) transform(it) else it }
        generation.value++
    }

    /** 고른 사진만 허용한다. 빈 목록이면 권한이 없는 것과 같다. 기기처럼 세대 번호는 오르지 않는다. */
    fun allowOnly(vararg ids: Long) { allowedIds = ids.toSet() }
    fun allowAll() { allowedIds = null }

    private var allowedIds: Set<Long>? = null
    private fun visible() = photos.value.filter { allowedIds?.contains(it.mediaStoreId) ?: true }

    override suspend fun generationToken(): String? = generation.value.toString().takeIf { allowedIds == null }

    var failsToAnswer = false

    /** 모든 사진을 읽은 횟수. */
    var reads = 0
        private set

    /** 사진을 읽은 바로 뒤에 한 번 부른다. */
    var afterNextRead: () -> Unit = {}

    override suspend fun queryDeletedIds(ids: Collection<Long>): Set<Long>? =
        if (failsToAnswer || allowedIds != null) null else ids.toSet() - photos.value.map { it.mediaStoreId }.toSet()

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow>? {
        reads++
        if (failsToAnswer) return null
        val rows = visible()
            .filter { !it.isTrashed }
            .sortedWith(newestFirst())
            .map {
                MediaStoreSyncRow(
                    mediaStoreId = it.mediaStoreId,
                    dateTakenUtc = it.dateTakenUtc,
                    dateModifiedUtc = it.dateModifiedUtc,
                    bucketId = it.bucketId,
                )
            }
        afterNextRead.also { afterNextRead = {} }()
        return rows
    }

    override suspend fun getById(id: Long): Photo? =
        visible().firstOrNull { it.mediaStoreId == id }

    override suspend fun queryTrashed(): List<TrashedPhoto>? = if (failsToAnswer) null else visible()
        .filter { it.isTrashed }
        .sortedWith(newestFirst())
        .map { TrashedPhoto(GridPhoto(it.mediaStoreId, it.dateTakenUtc, it.dateModifiedUtc), it.expiresUtc) }

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> = paged {
        visible().filter { !it.isTrashed && it.bucketId == bucketId }.sortedWith(newestFirst())
    }

    /** MediaStoreColumns.newestFirst 와 같은 순서. */
    private fun newestFirst(now: Long = System.currentTimeMillis()): Comparator<Photo> =
        compareBy<Photo, Long?>(nullsLast(naturalOrder())) { it.dateTakenUtc?.coerceAtMost(now) }
            .thenBy { it.mediaStoreId }
            .reversed()

    private val livePagingSources = LivePagingSources()

    override val revision = MutableStateFlow(0)

    override fun markChanged() {
        revision.value++
        livePagingSources.invalidateAll()
    }

    private fun paged(list: () -> List<Photo>): PagingSource<Int, Photo> =
        livePagingSources.track(OffsetPagingSource({ generation.value.toString() }) { offset, limit -> list().drop(offset).take(limit) })
}
