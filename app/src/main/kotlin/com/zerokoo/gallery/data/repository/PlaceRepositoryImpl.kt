package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.core.common.traced
import com.zerokoo.gallery.data.indexer.PlaceIndexer
import com.zerokoo.gallery.data.model.ClusterFinder
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.toGridPhoto
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.withContext
import java.time.ZoneId

/** [hidden] 은 색인에 아직 있어도 지도에서 뺄 사진이다. */
class PlaceRepositoryImpl(
    private val indexer: PlaceIndexer,
    dao: PhotoPlaceDao,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    hidden: Flow<Set<Long>>,
    scope: CoroutineScope = CoroutineScope(Dispatchers.Default),
) : PlaceRepository {
    override val isOn: Flow<Boolean> = indexer.isOn

    override val percent: Flow<Int?> = indexer.percent

    /** 찍은 곳을 읽는 동안에는 100장마다 새 목록이 온다. 그때마다 다시 묶지 않고 쉬었다가 마지막 것만 묶는다. */
    override val clusters: Flow<PlaceClusters> =
        combine(dao.placed().distinctUntilChanged(), hidden) { photos, hidden -> photos.filterNot { it.mediaStoreId in hidden } }
            .conflate()
            .transform { photos ->
                emit(traced("clusterPlaces") { PlaceClusters(photos) })
                delay(CLUSTER_PAUSE_MILLIS)
            }.shareIn(scope, SharingStarted.WhileSubscribed(stopTimeoutMillis = 5_000, replayExpirationMillis = 0), replay = 1)

    override fun isPermitted(): Boolean = indexer.isPermitted()

    override suspend fun turnOn() = indexer.turnOn()

    override suspend fun turnOff() = withContext(NonCancellable) { indexer.turnOff() }

    override fun photosFlow(key: PlaceKey): Flow<PhotosByMonth> {
        val finder = ClusterFinder(key.photoId)
        return combine(clusters, zones) { clusters, zone ->
            val photos =
                finder
                    .find(clusters, key.level)
                    ?.photos
                    .orEmpty()
                    .map { it.toGridPhoto() }
            // 격자에서는 「날짜 모름」이 맨 앞이다.
            photos.sortedBy { it.dateTakenUtc != null }.byMonth(zone, time.nowUtcMillis())
        }.distinctUntilChanged().flowOn(Dispatchers.Default)
    }

    private companion object {
        const val CLUSTER_PAUSE_MILLIS = 1_000L
    }
}
