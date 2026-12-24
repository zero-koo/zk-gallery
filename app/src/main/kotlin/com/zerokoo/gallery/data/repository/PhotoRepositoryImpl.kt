package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.ZoneId

class PhotoRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val favoriteDao: FavoriteDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    private val mutations: AndroidPhotoMutations? = null,
) : PhotoRepository {

    override fun photosByMonthFlow(): Flow<PhotosByMonth> =
        combine(source.visiblePhotos().map { rows -> rows.map { it.toGridPhoto() } }, zones) { photos, zone ->
            photos.byMonth(zone, time.nowUtcMillis())
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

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
