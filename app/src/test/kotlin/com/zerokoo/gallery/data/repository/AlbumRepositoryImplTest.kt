package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.cash.turbine.test
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.model.Album
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.AlbumPhotos
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneOffset

@RunWith(AndroidJUnit4::class)
class AlbumRepositoryImplTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private var now = Instant.parse("2026-06-04T00:00:00Z")
    private val time =
        object : TimeProvider {
            override fun nowInstant() = now

            override fun nowUtcMillis() = now.toEpochMilli()
        }
    private val zones = flowOf(ZoneOffset.UTC)
    private val repo: AlbumRepository by lazy { AlbumRepositoryImpl(source, rule.db.albumDao(), time, zones) }

    private suspend fun albums(kind: AlbumKind) = repo.albumsFlow().first().filter { it.key.kind == kind }

    private suspend fun manual(id: Long) = albums(AlbumKind.Manual).single { it.key.id == id }

    private suspend fun photosOf(
        kind: AlbumKind,
        id: Long,
    ) = repo.photosFlow(AlbumKey(kind, id)).first()

    private fun AlbumPhotos.ids() = photos.months.flatMap { it.photos }.map { it.mediaStoreId }

    private val Album.coverId get() = cover?.mediaStoreId

    /** 나중에 넣은 것을 가릴 수 있게 1초씩 흐른다. */
    private suspend fun addLater(
        albumId: Long,
        vararg ids: Long,
    ) {
        now = now.plusSeconds(1)
        repo.addToAlbum(albumId, ids.toList())
    }

    @Test fun `기기 앨범은 폴더마다 이름과 장수와 가장 늦게 찍은 표지를 주고, 많은 것부터 놓인다`() =
        runTest {
            source.setPhotos(
                listOf(
                    photo(1L, bucketId = 200L, bucketDisplayName = "Screenshots"),
                    photo(2L, bucketId = 100L, bucketDisplayName = "Camera", dateTakenUtc = 100L),
                    photo(3L, bucketId = 100L, bucketDisplayName = "Camera", dateTakenUtc = 300L),
                    photo(4L, bucketId = 100L, bucketDisplayName = "Camera", dateTakenUtc = 200L),
                    photo(5L, bucketId = 100L, bucketDisplayName = "Camera", dateTakenUtc = 400L, isTrashed = true),
                    photo(6L, bucketId = null),
                ),
            )
            albums(AlbumKind.System).map { listOf(it.key.id, it.name, it.count, it.coverId) } shouldBe
                listOf(listOf(100L, "Camera", 3, 3L), listOf(200L, "Screenshots", 1, 1L))
        }

    @Test fun `기기 앨범은 사진이 바뀌면 따라 바뀐다`() =
        runTest {
            source.setPhotos(listOf(photo(1L, bucketId = 100L)))
            repo.albumsFlow().test {
                awaitItem().single().count shouldBe 1

                source.add(photo(2L, bucketId = 200L, bucketDisplayName = "Download"))
                source.markChanged()
                awaitItem().map { it.name } shouldBe listOf("Download", "Camera")
            }
        }

    @Test fun `이미 있던 사진을 다시 넣으면 세지 않고 넣은 때도 그대로다`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L)))
            val id = repo.createAlbum("여행")
            addLater(id, 1L)
            addLater(id, 2L)
            now = now.plusSeconds(1)
            repo.addToAlbum(id, listOf(1L)) shouldBe 0
            manual(id).coverId shouldBe 2L
        }

    @Test fun `기기 앨범의 사진은 그 폴더의 것만 달로 나눠 준다`() =
        runTest {
            fun at(day: String) = Instant.parse("${day}T12:00:00Z").toEpochMilli()
            source.setPhotos(
                listOf(
                    photo(1L, bucketId = 100L, dateTakenUtc = at("2026-05-01")),
                    photo(2L, bucketId = 100L, dateTakenUtc = at("2026-06-01")),
                    photo(3L, bucketId = 200L, dateTakenUtc = at("2026-06-02")),
                ),
            )
            photosOf(AlbumKind.System, 100L).photos.months.map { month -> month.month to month.photos.map { it.mediaStoreId } } shouldBe
                listOf(YearMonth.of(2026, 6) to listOf(2L), YearMonth.of(2026, 5) to listOf(1L))
            photosOf(AlbumKind.System, 999L).let { it.album to it.ids() } shouldBe (null to emptyList())
        }

    @Test fun `내 앨범은 나중에 만든 것부터이고, 사진이 없으면 표지가 없다`() =
        runTest {
            repo.createAlbum("여행")
            repo.createAlbum("가족")
            repo.albumsFlow().first().map { Triple(it.name, it.count, it.cover) } shouldBe
                listOf(Triple("가족", 0, null), Triple("여행", 0, null))
        }

    @Test fun `내 앨범의 표지는 가장 나중에 넣은 사진이고, 사진은 최근에 찍은 것부터다`() =
        runTest {
            source.setPhotos((1L..4L).map { photo(it, dateTakenUtc = it) })
            val id = repo.createAlbum("여행")
            addLater(id, 2L, 4L)
            addLater(id, 1L)

            manual(id).let { it.count to it.coverId } shouldBe (3 to 1L)
            photosOf(AlbumKind.Manual, id).ids() shouldBe listOf(4L, 2L, 1L)
        }

    @Test fun `한꺼번에 넣으면 그 가운데 가장 최근 사진이 표지다`() =
        runTest {
            source.setPhotos((1L..3L).map { photo(it, dateTakenUtc = it) })
            val id = repo.createAlbum("여행")
            addLater(id, 1L, 3L, 2L)
            manual(id).coverId shouldBe 3L
        }

    @Test fun `띠에는 고른 표지가 먼저, 그 뒤로 최근 사진이 네 장까지 겹치지 않게 놓인다`() =
        runTest {
            source.setPhotos((1L..6L).map { photo(it, bucketId = 100L, dateTakenUtc = it) })
            val id = repo.createAlbum("여행")
            addLater(id, 1L, 2L, 3L, 4L, 5L)

            fun Album.stripIds() = strip.map { it.mediaStoreId }

            albums(AlbumKind.System).single().stripIds() shouldBe listOf(6L, 5L, 4L, 3L)
            manual(id).stripIds() shouldBe listOf(5L, 4L, 3L, 2L)
            repo.setCustomCover(id, 1L)
            manual(id).stripIds() shouldBe listOf(1L, 5L, 4L, 3L)
            repo.setCustomCover(id, 4L)
            manual(id).stripIds() shouldBe listOf(4L, 5L, 3L, 2L)
            repo.removeFromAlbum(id, listOf(1L, 2L, 3L, 4L))
            manual(id).stripIds() shouldBe listOf(5L)
        }

    @Test fun `고른 표지를 쓰다가, 그 사진이 안 보이거나 앨범에서 빠지면 저절로 정해지는 표지로 돌아간다`() =
        runTest {
            source.setPhotos((1L..3L).map { photo(it, dateTakenUtc = it) })
            val id = repo.createAlbum("여행")
            addLater(id, 1L, 2L, 3L)

            repo.setCustomCover(id, 1L)
            manual(id).let { it.coverId to it.hasChosenCover } shouldBe (1L to true)

            source.mutate(1L) { it.copy(isTrashed = true) }
            manual(id).let { it.coverId to it.hasChosenCover } shouldBe (3L to false)
            source.mutate(1L) { it.copy(isTrashed = false) }
            manual(id).coverId shouldBe 1L

            repo.removeFromAlbum(id, listOf(1L))
            manual(id).let { it.coverId to it.hasChosenCover } shouldBe (3L to false)
        }

    @Test fun `기기에서 지운 사진과 휴지통의 사진은 내 앨범에 보이지 않는다`() =
        runTest {
            source.setPhotos((1L..3L).map { photo(it) })
            val id = repo.createAlbum("여행")
            addLater(id, 1L, 2L, 3L)
            repo.photosFlow(AlbumKey(AlbumKind.Manual, id)).test {
                awaitItem().ids() shouldBe listOf(3L, 2L, 1L)

                source.delete(3L)
                source.mutate(2L) { it.copy(isTrashed = true) }
                source.markChanged()
                awaitItem().let { it.ids() to it.album?.count } shouldBe (listOf(1L) to 1)
            }
        }

    @Test fun `이름을 바꾸면 새 이름으로 온다`() =
        runTest {
            val id = repo.createAlbum("여행")
            repo.renameAlbum(id, "제주")
            manual(id).name shouldBe "제주"
            photosOf(AlbumKind.Manual, id).album?.name shouldBe "제주"
        }

    @Test fun `앨범을 지우면 그 앨범만 없어지고 사진과 다른 앨범은 남는다`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            val trip = repo.createAlbum("여행")
            val family = repo.createAlbum("가족")
            addLater(trip, 1L)
            addLater(family, 1L)

            repo.deleteAlbum(trip)

            repo.albumsFlow().first().map { it.name to it.count } shouldBe listOf("가족" to 1, "Camera" to 1)
            photosOf(AlbumKind.Manual, trip).let { it.album to it.ids() } shouldBe (null to emptyList())
            source.getById(1L)?.mediaStoreId shouldBe 1L
        }
}
