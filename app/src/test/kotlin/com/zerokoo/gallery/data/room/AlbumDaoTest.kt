package com.zerokoo.gallery.data.room

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.support.InMemoryRoomRule
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AlbumDaoTest {
    @get:Rule val rule = InMemoryRoomRule()
    private val dao get() = rule.db.albumDao()

    @Test fun `createAlbum returns a non-zero generated id`() =
        runTest {
            val id = dao.createAlbum(name = "Trip 2026", createdAt = 1L)
            id shouldNotBe 0L
        }

    @Test fun `renameAlbum updates the name`() =
        runTest {
            val id = dao.createAlbum("Original", 1L)
            dao.renameAlbum(id, "Renamed")
            val albums = dao.allAlbumsFlow().first()
            albums.single().name shouldBe "Renamed"
        }

    @Test fun `addToAlbum and queryMembers round-trip`() =
        runTest {
            val id = dao.createAlbum("Album", 1L)
            dao.addMembers(
                listOf(
                    AlbumMemberEntity(albumId = id, mediaStoreId = 10L, addedAt = 1L),
                    AlbumMemberEntity(albumId = id, mediaStoreId = 20L, addedAt = 2L),
                ),
            )
            val members = dao.membersFlow(id).first().map { it.mediaStoreId }
            members shouldContainExactlyInAnyOrder listOf(10L, 20L)
        }

    @Test fun `deleteAlbum cascades to album_members`() =
        runTest {
            val id = dao.createAlbum("Album", 1L)
            dao.addMembers(listOf(AlbumMemberEntity(id, 10L, 1L)))
            dao.deleteAlbum(id)
            dao.membersFlow(id).first().map { it.mediaStoreId } shouldBe emptyList()
        }

    @Test fun `removeFromAllAlbums removes only the given photos`() =
        runTest {
            val id = dao.createAlbum("Album", 1L)
            dao.addMembers(
                listOf(
                    AlbumMemberEntity(id, 1L, 1L),
                    AlbumMemberEntity(id, 2L, 1L),
                    AlbumMemberEntity(id, 3L, 1L),
                ),
            )
            dao.removeFromAllAlbums(listOf(2L))
            dao.membersFlow(id).first().map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 3L)
        }

    @Test fun `referencedIds covers members and custom covers`() =
        runTest {
            val id = dao.createAlbum("Album", 1L)
            dao.createAlbum("Empty", 1L)
            dao.addMembers(listOf(AlbumMemberEntity(id, 1L, 1L), AlbumMemberEntity(id, 2L, 1L)))
            dao.setCustomCover(id, 99L)
            dao.referencedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 99L)
        }

    @Test fun `clearCustomCovers clears covers that point to the given photos`() =
        runTest {
            val id = dao.createAlbum("Album", 1L)
            dao.setCustomCover(id, 99L)
            dao.clearCustomCovers(listOf(99L))
            val albums = dao.allAlbumsFlow().first()
            albums.single().customCoverMediaStoreId shouldBe null
        }
}
