package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull

class PhotoRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val favoriteDao: FavoriteDao,
    private val photoIndexDao: PhotoIndexDao,
    private val mutations: AndroidPhotoMutations? = null,
    private val pagingConfig: PagingConfig = PagingConfig(pageSize = 60, prefetchDistance = 30),
) : PhotoRepository {

    override fun pagingFlow(): Flow<PagingData<Photo>> = decorate(
        Pager(pagingConfig) { source.pagingSource() }.flow,
    )

    override fun pagingFlowForBucket(bucketId: Long): Flow<PagingData<Photo>> = decorate(
        Pager(pagingConfig) { source.pagingSourceForBucket(bucketId) }.flow,
    )

    /**
     * Batched-decorate: one favorites-set read per emission, applied to every page item.
     * Avoids the per-row LEFT JOIN cost at 20k+ photos (D7).
     */
    private fun decorate(pagingFlow: Flow<PagingData<Photo>>): Flow<PagingData<Photo>> =
        pagingFlow.combine(favoriteDao.favoriteIdsFlow()) { paging, favIds ->
            val favSet = favIds.toSet()
            paging.map { it.copy(isFavorite = it.mediaStoreId in favSet) }
        }

    // 색인의 수를 그대로 쓰면, 전체에서 일부로 줄었을 때 맞추기가 끝날 때까지 옛 수가 보인다.
    override fun visibleCountFlow(): Flow<Int> =
        photoIndexDao.countFlow().mapNotNull { source.queryRowsForSync()?.size }

    override suspend fun getById(id: Long): Photo? {
        val photo = source.getById(id) ?: return null
        val isFav = favoriteDao.isFavorite(id).first()
        return photo.copy(isFavorite = isFav)
    }

    override suspend fun buildTrashRequest(ids: List<Long>): IntentSender =
        requireMutations().buildTrashRequest(ids)
    override suspend fun buildRestoreRequest(ids: List<Long>): IntentSender =
        requireMutations().buildRestoreRequest(ids)
    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        requireMutations().buildDeletePermanentlyRequest(ids)

    private fun requireMutations(): AndroidPhotoMutations = mutations
        ?: throw UnsupportedOperationException(
            "Unit tests construct with mutations=null; instrumented tests provide it via Hilt",
        )
}
