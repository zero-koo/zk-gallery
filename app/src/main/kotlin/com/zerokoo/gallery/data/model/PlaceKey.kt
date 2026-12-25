package com.zerokoo.gallery.data.model

import kotlinx.serialization.Serializable

/** 지도에서 고른 묶음. 그 [level] 에서 [photoId] 가 든 묶음이다. 화면의 경로에 담으므로 위도와 경도를 쓰지 않는다. */
@Serializable
data class PlaceKey(
    val photoId: Long,
    val level: Int,
) {
    override fun toString() = "$photoId@$level"

    companion object {
        fun parse(text: String): PlaceKey = text.split('@').let { (photoId, level) -> PlaceKey(photoId.toLong(), level.toInt()) }
    }
}

/** 고른 묶음을 사진이 바뀐 뒤에도 찾는다. [photoId] 를 지우면 같은 묶음에 있던 다른 사진으로 찾는다. */
class ClusterFinder(
    private var photoId: Long,
) {
    private var together: List<PlacedPhoto> = emptyList()

    fun find(
        clusters: PlaceClusters,
        level: Int,
    ): FoundCluster? {
        val candidates = sequenceOf(photoId) + together.asSequence().map { it.mediaStoreId }
        val (id, cluster) = candidates.firstNotNullOfOrNull { id -> clusters.containing(id, level)?.let { id to it } } ?: return null
        photoId = id
        together = clusters.photosOf(cluster, level)
        return FoundCluster(PlaceKey(id, level), cluster, together)
    }
}

data class FoundCluster(
    val key: PlaceKey,
    val cluster: PlaceCluster,
    val photos: List<PlacedPhoto>,
)
