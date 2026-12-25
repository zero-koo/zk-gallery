package com.zerokoo.gallery.data.room

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.room.dao.PHOTOS_IN_AREA
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.random.Random
import kotlin.system.measureNanoTime

/** 사진 2만 장에서 지도의 영역으로 찾기. 걸린 시간은 logcat 의 `PhotoPlaceQuery` 에 남긴다. */
@RunWith(AndroidJUnit4::class)
class PhotoPlaceQueryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()

    @After fun cleanup() {
        db.close()
        context.deleteDatabase(NAME)
    }

    @Test fun finding_photos_by_area_uses_the_index() =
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

            found("world", MapArea(-90.0, -180.0, 90.0, 180.0)) shouldBe places.size
            found("city", MapArea(10.0, 20.0, 10.2, 20.2)) shouldBe
                places.count { it.latitude!! in 10.0..10.2 && it.longitude!! in 20.0..20.2 }
            found("street", MapArea(10.1, 20.1, 10.11, 20.11)) shouldBe
                places.count { it.latitude!! in 10.1..10.11 && it.longitude!! in 20.1..20.11 }

            val plan =
                db.query("EXPLAIN QUERY PLAN $PHOTOS_IN_AREA", arrayOf<Any>(10.0, 10.2, 20.0, 20.2)).use { c ->
                    generateSequence { if (c.moveToNext()) c.getString(c.getColumnIndexOrThrow("detail")) else null }.joinToString()
                }
            plan shouldContain "COVERING INDEX index_photo_place_latitude_longitude"
        }

    private suspend fun found(
        name: String,
        area: MapArea,
    ): Int {
        var count = 0
        val took =
            List(10) {
                measureNanoTime {
                    count =
                        db
                            .photoPlaceDao()
                            .photosIn(area.south, area.west, area.north, area.east)
                            .first()
                            .size
                } / 1_000_000.0
            }.sorted()
        // 잰 값을 남기는 것이 이 시험의 일이다.
        //noinspection LogConditional
        Log.i("PhotoPlaceQuery", "$name photos=$count median=%.1fms max=%.1fms".format(took[took.size / 2], took.last()))
        return count
    }

    private companion object {
        const val NAME = "zk_gallery_place_query_test.db"
        const val PHOTOS = 20_000L
    }
}
