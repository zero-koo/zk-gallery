package com.zerokoo.gallery.data.repository

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.core.common.FixedTimeProvider
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumRepositoryImplTest {

    @get:Rule val rule = InMemoryRoomRule()

    private val fakeSource = FakeMediaStorePhotoSource()
    private val time = FixedTimeProvider(Clock.fixed(Instant.parse("2026-06-04T00:00:00Z"), ZoneOffset.UTC))
    private val repo: AlbumRepository by lazy {
        AlbumRepositoryImpl(fakeSource, rule.db.albumDao(), time)
    }

    @Test fun `systemAlbumsFlow groups photos by BUCKET_ID`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L, bucketDisplayName = "Camera"),
            photo(2L, bucketId = 100L, bucketDisplayName = "Camera"),
            photo(3L, bucketId = 200L, bucketDisplayName = "Screenshots"),
        ))
        val albums = repo.systemAlbumsFlow().first()
        albums.size shouldBe 2
        albums.first { it.id == 100L }.name shouldBe "Camera"
        albums.first { it.id == 100L }.photoCount shouldBe 2
        albums.first { it.id == 200L }.name shouldBe "Screenshots"
        albums.first { it.id == 200L }.photoCount shouldBe 1
        albums.all { it.kind == AlbumKind.System } shouldBe true
    }

    @Test fun `system album cover is most-recent photo in bucket`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L, dateTakenUtc = 100L),
            photo(2L, bucketId = 100L, dateTakenUtc = 300L),
            photo(3L, bucketId = 100L, dateTakenUtc = 200L),
        ))
        val album = repo.systemAlbumsFlow().first().single()
        album.coverPhotoId shouldBe 2L
    }

    @Test fun `system albums exclude trashed photos`() = runTest {
        fakeSource.setPhotos(listOf(
            photo(1L, bucketId = 100L),
            photo(2L, bucketId = 100L, isTrashed = true),
        ))
        repo.systemAlbumsFlow().first().single().photoCount shouldBe 1
    }

    @Test fun `createAlbum returns generated id and manualAlbumsFlow reflects it`() = runTest {
        val id1 = repo.createAlbum("Trip")
        val id2 = repo.createAlbum("Family")
        id1 shouldNotBe 0L
        id2 shouldNotBe 0L
        val names = repo.manualAlbumsFlow().first().map { it.name }
        names shouldContainExactlyInAnyOrder listOf("Trip", "Family")
    }

    @Test fun `addToAlbum makes members visible via membersFlow`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L, 20L, 30L))
        repo.membersFlow(id).first() shouldContainExactlyInAnyOrder listOf(10L, 20L, 30L)
    }

    @Test fun `removeFromAlbum removes the listed members`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L, 20L, 30L))
        repo.removeFromAlbum(id, listOf(20L))
        repo.membersFlow(id).first() shouldContainExactlyInAnyOrder listOf(10L, 30L)
    }

    @Test fun `deleteAlbum cascades to album_members`() = runTest {
        val id = repo.createAlbum("Test")
        repo.addToAlbum(id, listOf(10L))
        repo.deleteAlbum(id)
        repo.membersFlow(id).first() shouldBe emptyList()
    }
}
