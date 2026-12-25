package com.zerokoo.gallery.data.repository

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.data.indexer.GenerationToken
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import com.zerokoo.gallery.data.indexer.PlaceIndexer
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakePlaceReader
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class IndexRepositoryImplTest {
    @get:Rule val room = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource().apply { setPhotos((1L..3L).map { photo(it) }) }
    private val tokenFile = File.createTempFile("gen", ".preferences_pb").apply { deleteOnExit() }
    private val dataStore = PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher())) { tokenFile }
    private val token = GenerationToken(dataStore)
    private val index by lazy {
        room.db.run {
            IndexRepositoryImpl(
                PhotoIndexer(
                    source,
                    db = this,
                    photoIndexDao = photoIndexDao(),
                    favoriteDao = favoriteDao(),
                    albumDao = albumDao(),
                    generationToken = token,
                ),
                PlaceIndexer(FakePlaceReader(), this, dataStore, startReading = { error("쓰지 않는다") }),
                workManager = { error("쓰지 않는다") },
            )
        }
    }
    private val favorites by lazy { FavoritesRepositoryImpl(room.db.favoriteDao(), DefaultTimeProvider) }
    private val albums by lazy { AlbumRepositoryImpl(source, room.db.albumDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC)) }

    private suspend fun indexed() = room.db.photoIndexDao().allIdsForSync()

    @Test fun `어긋난 색인을 고치고, 즐겨찾기와 앨범과 고른 표지는 그대로 둔다`() =
        runTest {
            index.rebuild() shouldBe true
            favorites.add(2L)
            val trip = albums.createAlbum("여행")
            albums.addToAlbum(trip, listOf(1L, 2L))
            albums.setCustomCover(trip, 1L)
            // MediaStore 의 판은 그대로라 보통의 맞추기는 고치지 않는다.
            room.db.photoIndexDao().deleteByIds(listOf(1L, 2L))
            room.db.photoIndexDao().upsertAll(listOf(PhotoIndexEntity(99L, 1L, 1L, 1L)))

            index.rebuild() shouldBe true

            indexed() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
            favorites.favoriteIdsFlow().first() shouldBe setOf(2L)
            val album = albums.photosFlow(AlbumKey(AlbumKind.Manual, trip)).first().album!!
            album.name shouldBe "여행"
            album.count shouldBe 2
            album.cover?.mediaStoreId shouldBe 1L
        }

    @Test fun `기기가 답하지 않으면 거짓이고, 있던 색인은 남는다`() =
        runTest {
            index.rebuild()
            source.failsToAnswer = true
            index.rebuild() shouldBe false
            indexed() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
            index.rebuildPercent.first() shouldBe null
        }

    @Test fun `다시 만드는 동안만 진행률이 있고, 첫 색인의 진행률은 그대로다`() =
        runTest {
            var seen: Pair<Int?, Int?>? = null
            source.afterNextRead =
                { seen = kotlinx.coroutines.runBlocking { index.rebuildPercent.first() to index.firstIndexPercent.first() } }
            index.rebuild()
            seen shouldBe (0 to null)
            index.rebuildPercent.first() shouldBe null
        }

    @Test fun `부른 화면이 닫혀도 끝까지 만든다`() =
        runTest {
            val screen = launch(start = CoroutineStart.UNDISPATCHED) { index.rebuild() }
            screen.cancelAndJoin()
            indexed() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)
        }
}
