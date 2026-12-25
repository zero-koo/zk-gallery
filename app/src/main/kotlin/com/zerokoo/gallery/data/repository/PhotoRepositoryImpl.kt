package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import java.lang.ref.WeakReference
import java.time.ZoneId

class PhotoRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val favoriteDao: FavoriteDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    private val mutations: AndroidPhotoMutations? = null,
) : PhotoRepository {
    /** 마지막으로 읽은 목록. 그것을 보이던 격자가 쥐고 있는 동안만 남는다. */
    private class Kept(
        val revision: Int,
        val photos: WeakReference<PhotosByMonth>,
    )

    @Volatile private var kept: Kept? = null

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun photosByMonthFlow(reuse: Boolean): Flow<PhotosByMonth> =
        combine(source.revision, zones, ::Pair)
            .mapLatest { (revision, zone) -> keptOf(revision, zone).takeIf { reuse } ?: read(revision, zone) }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    private fun keptOf(
        revision: Int,
        zone: ZoneId,
    ): PhotosByMonth? =
        kept
            ?.takeIf { it.revision == revision }
            ?.photos
            ?.get()
            ?.takeIf { it.zone == zone }

    private suspend fun read(
        revision: Int,
        zone: ZoneId,
    ): PhotosByMonth {
        val read = untilAnswered(source::queryRowsForSync).map { it.photo }.byMonth(zone, time.nowUtcMillis())
        // 같은 목록이면 화면의 StateFlow 는 앞의 것을 계속 쥔다. 새것을 기억하면 아무도 쥐지 않아 사라진다.
        val photos = kept?.photos?.get()?.takeIf { it == read } ?: read
        kept = Kept(revision, WeakReference(photos))
        return photos
    }

    override suspend fun getById(id: Long): Photo? {
        val photo = source.getById(id) ?: return null
        val isFav = favoriteDao.isFavorite(id).first()
        return photo.copy(isFavorite = isFav)
    }

    override suspend fun buildTrashRequest(ids: List<Long>): IntentSender = requireMutations().buildTrashRequest(ids)

    private fun requireMutations(): AndroidPhotoMutations =
        mutations
            ?: throw UnsupportedOperationException(
                "Unit tests construct with mutations=null; instrumented tests provide it via Hilt",
            )
}
