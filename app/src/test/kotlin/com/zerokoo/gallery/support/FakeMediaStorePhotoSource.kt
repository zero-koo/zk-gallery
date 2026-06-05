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
 * `currentGeneration()` ticks on every mutation — matches the production behavior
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

    override suspend fun currentGeneration(): Long = generation.value

    override suspend fun queryRowsForSync(): List<MediaStoreSyncRow> =
        photos.value
            .filter { !it.isTrashed }
            .map {
                MediaStoreSyncRow(
                    mediaStoreId = it.mediaStoreId,
                    dateTakenUtc = it.dateTakenUtc,
                    dateModifiedUtc = it.dateModifiedUtc,
                    bucketId = it.bucketId,
                )
            }

    override suspend fun getById(id: Long): Photo? =
        photos.value.firstOrNull { it.mediaStoreId == id }

    override suspend fun queryTrashedIds(): List<Long> =
        photos.value.filter { it.isTrashed }.map { it.mediaStoreId }

    override fun pagingSource(): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { !it.isTrashed }
            .sortedWith(
                compareByDescending<Photo> { it.dateTakenUtc ?: it.dateModifiedUtc }
                    .thenByDescending { it.mediaStoreId },
            )
    }

    override fun pagingSourceForBucket(bucketId: Long): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { !it.isTrashed && it.bucketId == bucketId }
            .sortedByDescending { it.dateTakenUtc ?: it.dateModifiedUtc }
    }

    override fun pagingSourceTrashed(): PagingSource<Int, Photo> = InMemoryPagingSource {
        photos.value.filter { it.isTrashed }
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
