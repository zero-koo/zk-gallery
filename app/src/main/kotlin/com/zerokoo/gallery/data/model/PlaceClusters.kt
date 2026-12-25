package com.zerokoo.gallery.data.model

import androidx.collection.MutableLongIntMap
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.sin
import kotlin.math.tanh

/** 지도 위의 핀 하나. [cover] 는 묶음에서 가장 최근에 찍은 사진이고, 같은 단계의 다른 묶음에는 없다. */
data class PlaceCluster(
    val latitude: Double,
    val longitude: Double,
    val count: Int,
    val cover: PlacedPhoto,
)

/**
 * 찍은 곳이 가까운 사진끼리 묶은 것. 지도를 키우는 단계마다 하나씩 미리 묶어 두어, 지도를 움직일 때는 찾기만 한다.
 * 높은 단계의 묶음을 합쳐 낮은 단계를 만들므로, 지도를 줄이면 묶음이 통째로 합쳐지고 키우면 그대로 나뉜다.
 *
 * 만드는 데 사진 2만 장이면 수십 ms 가 걸리니 화면 스레드에서 만들지 않는다.
 * @param photos 최근에 찍은 것부터.
 */
class PlaceClusters(
    private val photos: List<PlacedPhoto>,
) {
    /** 한 단계의 묶음. 자리는 온 세계를 1x1 로 편 메르카토르 지도의 것이다. [clusterOf] 는 사진마다 든 묶음의 번호다. */
    private class Level(
        val x: DoubleArray,
        val y: DoubleArray,
        val count: IntArray,
        val cover: IntArray,
        val clusterOf: IntArray,
    ) {
        val size get() = count.size
    }

    private val placeOf = MutableLongIntMap(photos.size).apply { photos.forEachIndexed { place, photo -> set(photo.mediaStoreId, place) } }

    /** 자리는 단계의 번호다. */
    private val levels: List<Level> =
        buildList {
            var level =
                Level(
                    x = DoubleArray(photos.size) { (photos[it].longitude + 180) / FULL_TURN % 1 },
                    y = DoubleArray(photos.size) { mercatorY(photos[it].latitude) },
                    count = IntArray(photos.size) { 1 },
                    cover = IntArray(photos.size) { it },
                    clusterOf = IntArray(photos.size) { it },
                )
            for (number in MAX_LEVEL downTo 0) {
                level = level.merged(radius = PIN_DISTANCE / (WORLD_DP * (1 shl number)))
                add(level)
            }
        }.asReversed()

    val photoCount: Int get() = photos.size

    /** [area] 안의 묶음. */
    fun within(
        area: MapArea,
        level: Int,
    ): List<PlaceCluster> =
        levels[level].run {
            (0 until size).map { cluster(it) }.filter { area.contains(it.latitude, it.longitude) }
        }

    /** 그 사진이 든 묶음. 없는 사진이면 null. */
    fun containing(
        photoId: Long,
        level: Int,
    ): PlaceCluster? =
        levels[level].run {
            val place = placeOf.getOrDefault(photoId, -1)
            if (place < 0) null else cluster(clusterOf[place])
        }

    /** 최근에 찍은 것부터. */
    fun photosOf(
        cluster: PlaceCluster,
        level: Int,
    ): List<PlacedPhoto> =
        levels[level].run {
            val number = clusterOf[placeOf[cluster.cover.mediaStoreId]]
            photos.filterIndexed { place, _ -> clusterOf[place] == number }
        }

    /** 모든 사진이 드는 가장 좁은 영역. 사진이 없으면 null. 날짜 변경선의 양쪽에 있으면 변경선을 걸친다. */
    fun area(): MapArea? {
        if (photos.isEmpty()) return null
        val longitudes = DoubleArray(photos.size) { photos[it].longitude }.apply { sort() }
        // 사진이 없는 가장 넓은 틈의 건너편이다.
        var west = longitudes.first()
        var east = longitudes.last()
        var widest = west + FULL_TURN - east
        for (i in 1..longitudes.lastIndex) {
            val gap = longitudes[i] - longitudes[i - 1]
            if (gap > widest) {
                widest = gap
                west = longitudes[i]
                east = longitudes[i - 1]
            }
        }
        return MapArea(photos.minOf { it.latitude }, west, photos.maxOf { it.latitude }, east)
    }

    private fun Level.cluster(number: Int): PlaceCluster {
        val cover = photos[cover[number]]
        // 한 장이면 셈하며 생긴 오차 없이 적힌 그대로다.
        return if (count[number] == 1) {
            PlaceCluster(cover.latitude, cover.longitude, 1, cover)
        } else {
            PlaceCluster(latitudeOf(y[number]), x[number] * FULL_TURN - 180, count[number], cover)
        }
    }

    /** 온 지도를 [cells] x [cells] 칸으로 나눠 칸마다 든 묶음을 이어 둔 것. 가까운 묶음을 이웃한 칸에서만 찾는다. */
    private class Cells(
        level: Level,
        private val cells: Int,
    ) {
        private val first = MutableLongIntMap(level.size)

        /** 같은 칸의 다음 묶음. 없으면 -1. */
        private val next = IntArray(level.size)

        init {
            for (i in 0 until level.size) {
                val cell = key(cellOf(level.x[i]), cellOf(level.y[i]))
                next[i] = first.getOrDefault(cell, -1)
                first[cell] = i
            }
        }

        private fun cellOf(at: Double) = (at * cells).toInt().coerceIn(0, cells - 1)

        private fun key(
            cellX: Int,
            cellY: Int,
        ) = cellX.toLong() * cells + cellY

        /** 그 자리의 칸과 둘레의 여덟 칸에 든 묶음. 지도의 왼쪽 끝과 오른쪽 끝은 이어져 있다. */
        inline fun forEachNear(
            x: Double,
            y: Double,
            action: (Int) -> Unit,
        ) {
            val rows = (cellOf(y) - 1).coerceAtLeast(0)..(cellOf(y) + 1).coerceAtMost(cells - 1)
            for (column in cellOf(x) - 1..cellOf(x) + 1) {
                for (row in rows) {
                    var i = first.getOrDefault(key(column.mod(cells), row), -1)
                    while (i >= 0) {
                        action(i)
                        i = next[i]
                    }
                }
            }
        }
    }

    /** 장수가 많은 묶음부터, [radius] 안에 있는 것을 하나로 합친다. 합친 것의 자리는 장수로 무게를 둔 가운데다. */
    private fun Level.merged(radius: Double): Level {
        val cells = Cells(this, (1 / radius).toInt())
        val bigFirst = LongArray(size) { (Int.MAX_VALUE - count[it]).toLong() shl Int.SIZE_BITS or it.toLong() }.apply { sort() }
        val into = IntArray(size) { -1 }
        val newX = DoubleArray(size)
        val newY = DoubleArray(size)
        val newCount = IntArray(size)
        val newCover = IntArray(size)
        var made = 0
        for (packed in bigFirst) {
            val center = packed.toInt()
            if (into[center] >= 0) continue
            var sumX = 0.0
            var sumY = 0.0
            var total = 0
            var newest = Int.MAX_VALUE
            cells.forEachNear(x[center], y[center]) { i ->
                val offX = (x[i] - x[center]).let { it - floor(it + 0.5) }
                val offY = y[i] - y[center]
                if (into[i] < 0 && offX * offX + offY * offY <= radius * radius) {
                    into[i] = made
                    sumX += offX * count[i]
                    sumY += offY * count[i]
                    total += count[i]
                    newest = minOf(newest, cover[i])
                }
            }
            newX[made] = (x[center] + sumX / total).mod(1.0)
            newY[made] = y[center] + sumY / total
            newCount[made] = total
            newCover[made] = newest
            made++
        }
        if (made == size) return this
        return Level(
            newX.copyOf(made),
            newY.copyOf(made),
            newCount.copyOf(made),
            newCover.copyOf(made),
            clusterOf = IntArray(clusterOf.size) { into[clusterOf[it]] },
        )
    }

    companion object {
        /** 지도를 더 키워도 이 단계의 묶음을 쓴다. 이 단계에서는 10m 안의 사진이 한 묶음이다. */
        const val MAX_LEVEL = 20

        /** 이만큼 떨어져야 다른 묶음이다. 핀의 너비와 비슷해 핀이 거의 겹치지 않는다. */
        private const val PIN_DISTANCE = 80.0

        /** 구글 지도에서 확대가 0 일 때 온 세계의 너비. 확대가 1 커지면 두 배가 된다. */
        const val WORLD_DP = 256.0

        private const val FULL_TURN = 360.0

        fun levelOf(zoom: Float): Int = floor(zoom).toInt().coerceIn(0, MAX_LEVEL)
    }
}

/** 극지방은 끝없이 늘어나므로 구글 지도처럼 위도 85도쯤에서 자른다. */
private fun mercatorY(latitude: Double): Double {
    val sine = sin(latitude * PI / 180)
    return (0.5 - ln((1 + sine) / (1 - sine)) / (2 * PI) / 2).coerceIn(0.0, 1.0)
}

private fun latitudeOf(y: Double): Double = asin(tanh((0.5 - y) * 2 * PI)) * 180 / PI
