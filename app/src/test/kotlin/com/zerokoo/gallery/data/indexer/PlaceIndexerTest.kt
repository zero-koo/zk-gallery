package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.mediastore.PlaceReading
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.repository.IndexRepositoryImpl
import com.zerokoo.gallery.data.repository.PlaceRepositoryImpl
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakePlaceReader
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainExactly
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PlaceIndexerTest {
    @get:Rule val room = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val reader = FakePlaceReader()
    private var starts = 0

    private fun store(): DataStore<Preferences> {
        val file = File.createTempFile("prefs", ".preferences_pb").apply { deleteOnExit() }
        return PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher())) { file }
    }

    private val photos by lazy {
        room.db.run {
            PhotoIndexer(
                source,
                db = this,
                photoIndexDao = photoIndexDao(),
                favoriteDao = favoriteDao(),
                albumDao = albumDao(),
                generationToken = GenerationToken(store()),
            )
        }
    }
    private val settings by lazy { store() }
    private val places by lazy { PlaceIndexer(reader, room.db, settings, startReading = { starts++ }, batchSize = 2) }
    private val repository by lazy { PlaceRepositoryImpl(places, room.db.photoPlaceDao()) }

    private suspend fun placed(area: MapArea = WORLD) = repository.photosIn(area).first().map { it.mediaStoreId }

    private suspend fun unread() =
        room.db
            .photoPlaceDao()
            .unread()
            .map { it.version.mediaStoreId }

    /** 담긴 줄 모두. [placed] 는 색인에 없는 사진의 줄을 보여 주지 않는다. */
    private fun rows() =
        room.db.query("SELECT mediaStoreId FROM photo_place ORDER BY 1", null).use { c ->
            generateSequence { if (c.moveToNext()) c.getLong(0) else null }.toList()
        }

    /** 사진 [ids] 를 색인에 넣는다. 번호가 클수록 최근 사진이다. */
    private suspend fun index(vararg ids: Long) {
        source.setPhotos(ids.map { photo(it, dateTakenUtc = it * 1_000L, dateModifiedUtc = 1_000L) })
        photos.incrementalSync()
    }

    @Test fun `켜기 전에는 읽지 않는다`() =
        runTest {
            index(1L)
            places.catchUp()
            places.readUnread()
            reader.asked.shouldBeEmpty()
            starts shouldBe 0
        }

    @Test fun `권한이 없으면 켜지지 않는다`() =
        runTest {
            reader.permitted = false
            repository.turnOn()
            repository.isOn.first() shouldBe false
            starts shouldBe 0
        }

    @Test fun `곳이 있는 사진, 없는 사진, 읽지 못한 사진, 아직 읽지 않은 사진을 가른다`() =
        runTest {
            index(1L, 2L, 3L)
            reader.place(1L, 10.0, 20.0)
            reader.answers[3L] = PlaceReading.Unreadable
            repository.turnOn()
            repository.isOn.first() shouldBe true
            starts shouldBe 1
            places.readUnread()
            placed() shouldContainExactly listOf(1L)
            // 곳이 없는 2 는 다시 읽지 않고, 읽지 못한 3 은 남는다.
            unread() shouldContainExactly listOf(3L)
            index(1L, 2L, 3L, 4L)
            unread() shouldContainExactly listOf(4L, 3L)
        }

    @Test fun `읽지 못한 사진은 한 번에 한 번, 모두 세 번만 읽는다`() =
        runTest {
            index(1L)
            reader.answers[1L] = PlaceReading.Unreadable
            places.turnOn()
            places.readUnread()
            reader.asked.size shouldBe 1
            repeat(5) { places.readUnread() }
            reader.asked.size shouldBe 3
            starts = 0
            places.catchUp()
            starts shouldBe 0

            source.mutate(1L) { it.copy(dateModifiedUtc = 2_000L) }
            photos.incrementalSync()
            reader.place(1L, 10.0, 20.0)
            places.readUnread()
            placed() shouldContainExactly listOf(1L)
        }

    @Test fun `최근 사진부터 읽고, 도중에 끝나면 읽은 것은 보이고 나머지만 이어서 읽는다`() =
        runTest {
            index(1L, 2L, 3L, 4L, 5L)
            (1L..5L).forEach { reader.place(it, 10.0, 20.0) }
            places.turnOn()
            reader.beforeRead = { if (it == 2L) throw CancellationException("앱이 꺼졌다") }
            shouldThrow<CancellationException> { places.readUnread() }
            placed() shouldContainExactlyInAnyOrder listOf(5L, 4L)
            places.percent.value shouldBe null

            reader.beforeRead = {}
            reader.asked.clear()
            places.readUnread()
            reader.asked shouldContainExactly listOf(3L, 2L, 1L)
            placed() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L, 4L, 5L)
        }

    @Test fun `고치거나 더한 사진만 다시 읽고, 지운 사진의 곳은 사라진다`() =
        runTest {
            index(1L, 2L, 3L)
            (1L..4L).forEach { reader.place(it, 10.0, 20.0) }
            places.turnOn()
            places.readUnread()
            reader.asked.clear()

            source.mutate(2L) { it.copy(dateModifiedUtc = 2_000L) }
            source.delete(3L)
            source.add(photo(4L, dateTakenUtc = 4_000L, dateModifiedUtc = 1_000L))
            reader.answers[2L] = PlaceReading.NoPlace
            photos.incrementalSync()
            placed() shouldContainExactlyInAnyOrder listOf(1L, 2L)
            rows() shouldContainExactly listOf(1L, 2L)
            places.readUnread()

            reader.asked shouldContainExactly listOf(4L, 2L)
            placed() shouldContainExactlyInAnyOrder listOf(1L, 4L)
        }

    @Test fun `폴더만 옮긴 사진은 다시 읽지 않는다`() =
        runTest {
            index(1L)
            reader.place(1L, 10.0, 20.0)
            places.turnOn()
            places.readUnread()
            source.mutate(1L) { it.copy(bucketId = 99L) }
            photos.incrementalSync()
            unread().shouldBeEmpty()
            placed() shouldContainExactly listOf(1L)
        }

    @Test fun `읽는 사이에 더해진 사진도 읽고, 지워진 사진은 담지 않는다`() =
        runTest {
            index(1L, 2L)
            (1L..3L).forEach { reader.place(it, 10.0, 20.0) }
            places.turnOn()
            reader.beforeRead = { if (it == 1L) index(2L, 3L) }
            places.readUnread()
            placed() shouldContainExactlyInAnyOrder listOf(2L, 3L)
            rows() shouldContainExactly listOf(2L, 3L)
        }

    @Test fun `끄면 읽어 둔 곳이 모두 지워지고, 읽던 묶음도 담지 않는다`() =
        runTest {
            index(1L, 2L, 3L, 4L)
            (1L..4L).forEach { reader.place(it, 10.0, 20.0) }
            places.turnOn()
            reader.beforeRead = { if (it == 1L) repository.turnOff() }
            places.readUnread()
            repository.isOn.first() shouldBe false
            rows().shouldBeEmpty()
            unread().size shouldBe 4
        }

    @Test fun `끄다가 앱이 죽어도 켜진 채로 돌아오지 않고, 다음에 마저 지운다`() =
        runTest {
            index(1L)
            reader.place(1L, 10.0, 20.0)
            places.turnOn()
            places.readUnread()
            room.db.query("CREATE TEMP TRIGGER dies BEFORE DELETE ON photo_place BEGIN SELECT RAISE(ABORT, 'dies'); END", null).use {
                it.moveToFirst()
            }
            shouldThrow<Exception> { repository.turnOff() }
            rows() shouldContainExactly listOf(1L)
            repository.isOn.first() shouldBe false

            room.db.query("DROP TRIGGER dies", null).use { it.moveToFirst() }
            places.catchUp()
            rows().shouldBeEmpty()
            starts shouldBe 1
        }

    @Test fun `권한이 꺼지면 지우고, 돌아와도 다시 켜기 전에는 읽지 않는다`() =
        runTest {
            index(1L, 2L)
            reader.place(1L, 10.0, 20.0)
            places.turnOn()
            places.readUnread()
            reader.permitted = false
            places.forgetIfOff()
            rows().shouldBeEmpty()

            reader.permitted = true
            reader.asked.clear()
            places.catchUp()
            places.readUnread()
            repository.isOn.first() shouldBe false
            reader.asked.shouldBeEmpty()
        }

    @Test fun `읽는 도중에 권한이 꺼지면 곳이 없는 사진으로 적지 않고 모두 지운다`() =
        runTest {
            index(1L, 2L, 3L, 4L)
            (1L..4L).forEach { reader.place(it, 10.0, 20.0) }
            places.turnOn()
            reader.beforeRead = { if (it == 1L) reader.permitted = false }
            places.readUnread()
            placed().shouldBeEmpty()
            unread().size shouldBe 4
            repository.isOn.first() shouldBe false
        }

    @Test fun `색인을 다시 만들면 모두 다시 읽고, 그동안에도 전에 읽은 곳이 보인다`() =
        runTest {
            index(1L, 2L)
            reader.place(1L, 10.0, 20.0)
            reader.answers[2L] = PlaceReading.Unreadable
            places.turnOn()
            repeat(3) { places.readUnread() }
            reader.asked.clear()

            IndexRepositoryImpl(photos, places, workManager = { error("쓰지 않는다") }).rebuild() shouldBe true
            placed() shouldContainExactly listOf(1L)
            places.readUnread()
            reader.asked shouldContainExactly listOf(2L, 1L)
        }

    @Test fun `지도의 영역으로 찾고, 날짜 변경선을 걸친 영역도 찾는다`() =
        runTest {
            index(1L, 2L, 3L)
            reader.place(1L, 10.0, 20.0)
            reader.place(2L, 10.0, 179.0)
            reader.place(3L, -10.0, -179.0)
            places.turnOn()
            places.readUnread()
            placed(MapArea(south = 0.0, west = 0.0, north = 20.0, east = 180.0)) shouldContainExactlyInAnyOrder listOf(1L, 2L)
            placed(MapArea(south = -20.0, west = 170.0, north = 20.0, east = -170.0)) shouldContainExactlyInAnyOrder listOf(2L, 3L)
            repository
                .photosIn(WORLD)
                .first()
                .first { it.mediaStoreId == 1L }
                .dateTakenUtc shouldBe 1_000L
        }

    private companion object {
        val WORLD = MapArea(south = -90.0, west = -180.0, north = 90.0, east = 180.0)
    }
}
