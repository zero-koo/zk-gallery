package com.zerokoo.gallery.support

import androidx.paging.PagingSource
import androidx.paging.PagingState
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.MediaStoreSyncRow
import com.zerokoo.gallery.data.model.Photo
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

    /** 사진을 읽은 바로 뒤에 한 번 부른다. */
    var afterNextRead: () -> Unit = {}

    override suspend fun queryDeletedIds(ids: Collection<Long>): Set<Long>? =
        if (failsToAnswer || allowedIds != null) null else ids.toSet() - photos.value.map { it.mediaStoreId }.toSet()

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow>? {
        if (failsToAnswer) return null
        val rows = visible()
            .filter { !it.isTrashed }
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

    override suspend fun queryTrashedIds(): List<Long>? =
        if (failsToAnswer) null else visible().filter { it.isTrashed }.map { it.mediaStoreId }

    override fun pagingSource(): PagingSource<Int, Photo> = InMemoryPagingSource {
        visible().filter { !it.isTrashed }
            .sortedWith(
                compareByDescending<Photo> { it.dateTakenUtc ?: it.dateModifiedUtc }
                    .thenByDescending { it.mediaStoreId },
            )
    }

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> = InMemoryPagingSource {
        visible().filter { !it.isTrashed && it.bucketId == bucketId }
            .sortedByDescending { it.dateTakenUtc ?: it.dateModifiedUtc }
    }

    override fun pagingSourceTrashed(): PagingSource<Int, Photo> = InMemoryPagingSource {
        visible().filter { it.isTrashed }
    }

    /** Simple offset-paging source over a snapshot-at-query-time list. */
    private class InMemoryPagingSource(
        private val sourceProvider: () -> List<Photo>,
    ) : PagingSource<Int, Photo>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, Photo> {
            val all = sourceProvider()
            val start = params.key ?: 0
            val end = (start + params.loadSize).coerceAtMost(all.size)
            val items = if (start >= all.size) emptyList() else all.subList(start, end)
            return LoadResult.Page(
                data = items,
                prevKey = if (start == 0) null else (start - params.loadSize).coerceAtLeast(0),
                nextKey = if (end >= all.size) null else end,
            )
        }
        override fun getRefreshKey(state: PagingState<Int, Photo>): Int? =
            state.anchorPosition?.let { (it - state.config.pageSize / 2).coerceAtLeast(0) }
    }
}
