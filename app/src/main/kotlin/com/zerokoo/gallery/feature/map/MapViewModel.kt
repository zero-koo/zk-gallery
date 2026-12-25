package com.zerokoo.gallery.feature.map

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.core.common.longEnoughToTell
import com.zerokoo.gallery.data.model.ClusterFinder
import com.zerokoo.gallery.data.model.FoundCluster
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlaceCluster
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.toGridPhoto
import com.zerokoo.gallery.data.repository.PlaceRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject

/** 지금 보고 있는 지도. 핀이 끝에서 갑자기 나타나지 않게 [area] 는 화면보다 조금 넓다. */
data class Viewport(
    val area: MapArea,
    val level: Int,
)

/** 지도에 놓을 핀. [all] 로는 앞 단계의 핀이 어디로 합쳐지고 나뉘는지 찾는다. */
data class Pins(
    val all: PlaceClusters,
    val level: Int,
    val shown: List<PlaceCluster>,
)

/** [percent] 는 찍은 곳을 읽는 동안에만 있다. [everywhere] 는 모든 사진이 드는 영역이고, 찍은 곳이 있는 사진이 없으면 null 이다. */
data class MapUiState(
    val photoCount: Int,
    val everywhere: MapArea?,
    val percent: Int?,
    val pins: Pins?,
    val selected: SelectedPlace?,
)

/** 고른 묶음. [days] 는 처음 찍은 날과 마지막에 찍은 날이고, 날짜를 아는 사진이 없으면 null 이다. */
data class SelectedPlace(
    val key: PlaceKey,
    val cluster: PlaceCluster,
    val photos: List<GridPhoto>,
    val days: Pair<LocalDate, LocalDate>?,
    val today: LocalDate,
    val zone: ZoneId,
) {
    constructor(found: FoundCluster, nowUtc: Long, zone: ZoneId) : this(
        key = found.key,
        cluster = found.cluster,
        photos = found.photos.map { it.toGridPhoto() },
        days =
            found.photos
                .mapNotNull { it.dateTakenUtc }
                .takeIf { it.isNotEmpty() }
                ?.let { it.min().dayIn(zone) to it.max().dayIn(zone) },
        today = nowUtc.dayIn(zone),
        zone = zone,
    )
}

private fun Long.dayIn(zone: ZoneId): LocalDate = Instant.ofEpochMilli(this).atZone(zone).toLocalDate()

@HiltViewModel
class MapViewModel
    @Inject
    constructor(
        private val saved: SavedStateHandle,
        places: PlaceRepository,
        private val time: TimeProvider,
    ) : ViewModel() {
        private val viewport = MutableStateFlow<Viewport?>(null)

        /** 고른 묶음. 지도를 키우고 줄이면 고를 때 대표였던 사진이 든 묶음을 따라간다. */
        private val selection = MutableStateFlow(saved.get<Long>(SELECTED)?.let(::ClusterFinder))

        /** 아직 읽지 못했으면 null. */
        val state: StateFlow<MapUiState?> =
            combine(
                places.clusters.map { it to it.area() },
                viewport,
                selection,
                longEnoughToTell(places.percent),
                places.percent.map { it != null }.distinctUntilChanged(),
            ) { (clusters, everywhere), view, finder, percent, reading ->
                // 읽기를 막 시작했을 때는 찍은 곳이 없는지 아직 모른다.
                if (everywhere == null && reading && percent == null) return@combine null
                MapUiState(
                    photoCount = clusters.photoCount,
                    everywhere = everywhere,
                    percent = percent,
                    pins = view?.let { Pins(clusters, it.level, clusters.within(it.area, it.level)) },
                    selected =
                        view?.let { finder?.find(clusters, it.level) }?.let {
                            SelectedPlace(it, time.nowUtcMillis(), ZoneId.systemDefault())
                        },
                )
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), initialValue = null)

        fun onMove(view: Viewport) {
            viewport.value = view
        }

        fun select(cluster: PlaceCluster) {
            saved[SELECTED] = cluster.cover.mediaStoreId
            selection.value = ClusterFinder(cluster.cover.mediaStoreId)
        }

        fun unselect() {
            saved.remove<Long>(SELECTED)
            selection.value = null
        }

        private companion object {
            const val SELECTED = "selected"
        }
    }
