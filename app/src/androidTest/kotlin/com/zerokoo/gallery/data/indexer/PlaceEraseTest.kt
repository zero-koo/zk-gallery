package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.PlaceReader
import com.zerokoo.gallery.data.mediastore.PlaceReading
import com.zerokoo.gallery.data.model.Place
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.nio.ByteBuffer

/** 끈 뒤에는 데이터베이스의 파일 어디에도 좌표가 남지 않는다. */
@RunWith(AndroidJUnit4::class)
class PlaceEraseTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, NAME).build()
    private val settings = File(context.cacheDir, "place_erase_test.preferences_pb")
    private val reader =
        object : PlaceReader {
            override fun isPermitted() = true

            override suspend fun read(mediaStoreId: Long) = PlaceReading.Found(checkNotNull(Place.of(LATITUDE, LONGITUDE)))
        }

    @After fun cleanup() {
        db.close()
        context.deleteDatabase(NAME)
        settings.delete()
    }

    @Test fun turning_off_leaves_no_place_in_the_files() =
        runBlocking<Unit>(Dispatchers.IO) {
            db.photoIndexDao().upsertAll((1L..PHOTOS).map { PhotoIndexEntity(it, it, 1L, 1L) })
            val places = PlaceIndexer(reader, db, PreferenceDataStoreFactory.create { settings }, startReading = {})
            places.turnOn()
            places.readUnread()
            (traces() > 0) shouldBe true

            // 지도가 열려 있으면 지우는 순간에 질의가 다시 돈다.
            val map = launch { db.photoPlaceDao().photosIn(-90.0, -180.0, 90.0, 180.0).collect {} }
            places.turnOff()
            places.forgetIfOff()
            map.cancel()
            places.isOn.first() shouldBe false
            traces() shouldBe 0
        }

    private fun traces(): Int {
        val wanted = ByteBuffer.allocate(Double.SIZE_BYTES).putDouble(LATITUDE).array()
        return listOf("", "-wal").map { File(context.getDatabasePath(NAME).path + it) }.filter { it.exists() }.sumOf { file ->
            val bytes = file.readBytes()
            (0..bytes.size - wanted.size).count { at -> wanted.indices.all { bytes[at + it] == wanted[it] } }
        }
    }

    private companion object {
        const val NAME = "zk_gallery_place_erase_test.db"
        const val PHOTOS = 1_000L
        const val LATITUDE = 12.3456789
        const val LONGITUDE = 23.4567891
    }
}
