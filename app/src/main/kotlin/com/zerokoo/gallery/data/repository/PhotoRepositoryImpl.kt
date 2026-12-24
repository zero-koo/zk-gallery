package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotoMonth
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId

class PhotoRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val favoriteDao: FavoriteDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    private val mutations: AndroidPhotoMutations? = null,
    private val pagingConfig: PagingConfig = PagingConfig(pageSize = 60, prefetchDistance = 30),
) : PhotoRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun photosByMonthFlow(): Flow<PhotosByMonth> =
        combine(source.revision.mapLatest { readGrid() }, zones, ::byMonth)
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    /** MediaStore 의 프로세스가 도중에 죽으면 답이 없다. 다시 뜰 때까지 되풀이한다. */
    private suspend fun readGrid(): List<GridPhoto> {
        while (true) {
            source.queryRowsForSync()?.let { rows ->
                return rows.map { GridPhoto(it.mediaStoreId, it.dateTakenUtc, it.dateModifiedUtc) }
            }
            delay(1_000L)
        }
    }

    /** 앞날의 사진은 줄을 세울 때 지금으로 보므로 이번 달에 넣는다. 그대로 나누면 같은 달이 여러 번 나올 수 있다. */
    private fun byMonth(newestFirst: List<GridPhoto>, zone: ZoneId): PhotosByMonth {
        val now = time.nowUtcMillis()
        val months = newestFirst.groupBy { photo ->
            photo.dateTakenUtc?.let { YearMonth.from(Instant.ofEpochMilli(minOf(it, now)).atZone(zone)) }
        }
        return PhotosByMonth(zone, months.map { (month, photos) -> PhotoMonth(month, photos) })
    }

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
