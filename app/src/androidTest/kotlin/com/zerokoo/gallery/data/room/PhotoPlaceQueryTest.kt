package com.zerokoo.gallery.data.room

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.system.measureNanoTime

/** 사진 2만 장의 찍은 곳을 읽고 묶기. 걸린 시간은 logcat 의 `PhotoPlaceQuery` 에 남긴다. */
@RunWith(AndroidJUnit4::class)
class PhotoPlaceQueryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()

    @After fun cleanup() {
        db.close()
        context.deleteDatabase(NAME)
    }

    @Test fun twenty_thousand_photos_are_read_and_grouped() =
        runBlocking<Unit> {
            val random = Random(1)
            val places =
                (1L..PHOTOS).map { id ->
                    // 다섯 도시에 몰려 있고 가끔 먼 곳에서 찍는다.
                    val spread = if (id % 10 == 0L) 40.0 else 0.2
                    PhotoPlaceEntity(id, 1L, id % 5 * 10 + random.nextDouble() * spread, id % 5 * 20 + random.nextDouble() * spread, 0)
                }
            db.photoIndexDao().upsertAll(places.map { PhotoIndexEntity(it.mediaStoreId, it.mediaStoreId, 1L, 1L) })
            db.photoPlaceDao().upsertAll(places)

            val photos = measured("read") { db.photoPlaceDao().placed().first() }
            photos.map { it.mediaStoreId } shouldBe (PHOTOS downTo 1L).toList()
            val clusters = measured("group") { PlaceClusters(photos) }
            val world = MapArea(-90.0, -180.0, 90.0, 180.0)
            (0..PlaceClusters.MAX_LEVEL).forEach { level -> clusters.within(world, level).sumOf { it.count } shouldBe photos.size }
            val city = MapArea(10.0, 20.0, 10.2, 20.2)
            measured("find") { clusters.within(city, 12) }
        }

    private suspend fun <T> measured(
        name: String,
        block: suspend () -> T,
    ): T {
        var result: T? = null
        val took = List(10) { measureNanoTime { result = block() } / 1_000_000.0 }.sorted()
        // 잰 값을 남기는 것이 이 시험의 일이다.
        //noinspection LogConditional
        Log.i("PhotoPlaceQuery", "$name median=%.1fms max=%.1fms".format(took[took.size / 2], took.last()))
        return result!!
    }

    private companion object {
        const val NAME = "zk_gallery_place_query_test.db"
        const val PHOTOS = 20_000L
    }
}
