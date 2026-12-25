package com.zerokoo.gallery.data.model

import com.zerokoo.gallery.support.placed
import io.kotest.matchers.collections.shouldBeUnique
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random
import kotlin.system.measureTimeMillis

class PlaceClustersTest {
    private val world = MapArea(south = -90.0, west = -180.0, north = 90.0, east = 180.0)

    private fun PlaceClusters.at(level: Int) = within(world, level)

    /** 다섯 도시에 몰려 있고 가끔 먼 곳에서 찍는다. */
    private fun cities(count: Int): List<PlacedPhoto> {
        val random = Random(1)
        return (count.toLong() downTo 1L).map { id ->
            val spread = if (id % 10 == 0L) 40.0 else 0.2
            placed(id, id % 5 * 10 + random.nextDouble() * spread, id % 5 * 20 + random.nextDouble() * spread)
        }
    }

    @Test fun `가까운 사진은 묶이고, 대표는 가장 최근 사진이고, 핀은 가운데에 놓인다`() {
        val clusters = PlaceClusters(listOf(placed(3, 10.0, 20.002), placed(2, 10.0, 20.0), placed(1, 40.0, 60.0)))
        val (pair, alone) = clusters.at(10).sortedByDescending { it.count }
        pair.count shouldBe 2
        pair.cover.mediaStoreId shouldBe 3L
        pair.longitude shouldBe (20.001 plusOrMinus 1e-6)
        alone shouldBe PlaceCluster(40.0, 60.0, 1, clusters.photosOf(alone, 10).single())
    }

    @Test fun `어느 단계에서도 사진은 빠지거나 겹치지 않고, 대표는 서로 다르다`() {
        val photos = cities(3_000)
        val clusters = PlaceClusters(photos)
        (0..PlaceClusters.MAX_LEVEL).forEach { level ->
            val shown = clusters.at(level)
            shown.sumOf { it.count } shouldBe photos.size
            shown.map { it.cover.mediaStoreId }.shouldBeUnique()
        }
    }

    @Test fun `지도를 키우면 묶음이 그대로 나뉘고, 줄이면 통째로 합쳐진다`() {
        val clusters = PlaceClusters(cities(3_000))
        (1..PlaceClusters.MAX_LEVEL).forEach { level ->
            clusters.at(level).forEach { small ->
                val parents =
                    clusters
                        .photosOf(small, level)
                        .map { clusters.containing(it.mediaStoreId, level - 1)!!.cover.mediaStoreId }
                        .toSet()
                parents shouldHaveSize 1
            }
        }
    }

    @Test fun `같은 단계의 핀은 서로 가리지 않을 만큼 떨어져 있다`() {
        val level = 8
        val shown = PlaceClusters(cities(3_000)).at(level)
        // 자리는 장수로 무게를 두어 옮기므로 80dp 보다 조금 가까워질 수 있다. 핀의 반지름보다 가까우면 안 된다.
        val degreesPerDp = 360.0 / (256 shl level)
        shown.forEachIndexed { i, one ->
            shown.drop(i + 1).none {
                abs(it.longitude - one.longitude) < 24 * degreesPerDp && abs(it.latitude - one.latitude) < 24 * degreesPerDp
            } shouldBe
                true
        }
    }

    @Test fun `날짜 변경선의 양쪽에 있는 가까운 사진은 한 묶음이고, 영역도 변경선을 걸친다`() {
        val clusters = PlaceClusters(listOf(placed(2, -10.0, 179.999), placed(1, -10.0, -179.999)))
        val pin = clusters.at(8).single()
        pin.count shouldBe 2
        abs(pin.longitude) shouldBe (180.0 plusOrMinus 1e-6)
        clusters.area() shouldBe MapArea(-10.0, 179.999, -10.0, -179.999)

        val across = MapArea(south = -20.0, west = 170.0, north = 0.0, east = -170.0)
        clusters.within(across, PlaceClusters.MAX_LEVEL).map { it.cover.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 2L)
        clusters.within(MapArea(-20.0, 170.0, 0.0, 180.0), PlaceClusters.MAX_LEVEL).map { it.cover.mediaStoreId } shouldContainExactly
            listOf(2L)
    }

    @Test fun `극지방의 사진도 묶인다`() {
        PlaceClusters(listOf(placed(2, 90.0, 0.0), placed(1, -90.0, 0.0))).at(3) shouldHaveSize 2
    }

    @Test fun `사진이 없으면 핀도 영역도 없다`() {
        val none = PlaceClusters(emptyList())
        none.at(0).shouldBe(emptyList())
        none.area().shouldBeNull()
    }

    @Test fun `2만 장이 한곳에 몰려 있어도 금방 묶는다`() {
        val random = Random(2)
        val same = (20_000L downTo 1L).map { placed(it, 10.0, 20.0) }
        val near = (20_000L downTo 1L).map { placed(it, 10 + random.nextDouble() * 1e-3, 20 + random.nextDouble() * 1e-3) }
        listOf(same, near, cities(20_000)).forEach { photos ->
            measureTimeMillis { PlaceClusters(photos).at(0).sumOf { it.count } shouldBe 20_000 } shouldBeLessThan 5_000L
        }
    }

    @Test fun `고른 묶음은 지도를 키우고 줄여도, 고를 때 누른 사진을 지워도 따라간다`() {
        val photos = listOf(placed(3, 10.0, 20.002), placed(2, 10.0, 20.0), placed(1, 40.0, 60.0))
        val finder = ClusterFinder(photoId = 3)
        finder.find(PlaceClusters(photos), 10)!!.photos.map { it.mediaStoreId } shouldContainExactly listOf(3L, 2L)
        finder.find(PlaceClusters(photos), 0)!!.cluster.count shouldBe 3
        finder.find(PlaceClusters(photos), 20)!!.photos.map { it.mediaStoreId } shouldContainExactly listOf(3L)

        finder.find(PlaceClusters(photos), 10)
        finder.find(PlaceClusters(photos.drop(1)), 10)!!.key shouldBe PlaceKey(2L, 10)
        finder.find(PlaceClusters(photos.takeLast(1)), 10).shouldBeNull()
    }

    @Test fun `경로에 담는 글에서 그대로 되살아난다`() {
        PlaceKey.parse(PlaceKey(123L, 17).toString()) shouldBe PlaceKey(123L, 17)
    }
}
