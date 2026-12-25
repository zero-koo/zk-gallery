package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

/** 보이지 않게 된 사진과 완전히 지워진 사진을 가려, 즐겨찾기와 내 앨범에서 지워진 것만 뺀다. */
@RunWith(AndroidJUnit4::class)
class PhotoIndexerUserRecordsTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val token =
        GenerationToken(
            PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher())) { tokenFile },
        )
    private val indexer by lazy {
        PhotoIndexer(
            source,
            db = rule.db,
            photoIndexDao = rule.db.photoIndexDao(),
            favoriteDao = rule.db.favoriteDao(),
            albumDao = rule.db.albumDao(),
            generationToken = token,
            batchSize = 10,
        )
    }

    @Test fun `권한이 꺼져도 즐겨찾기와 앨범이 남고 다시 허용하면 색인이 찬다`() =
        runTest {
            val albumId = keepPhotoTwo()

            source.allowOnly()
            source.add(photo(3L))
            indexer.incrementalSync()
            indexedIds() shouldBe emptySet()
            assertPhotoTwoIsKept(albumId)

            source.allowAll()
            indexer.incrementalSync()
            indexedIds() shouldBe setOf(1L, 2L, 3L)
            assertPhotoTwoIsKept(albumId)
        }

    @Test fun `일부만 허용해도 즐겨찾기와 앨범이 남는다`() =
        runTest {
            val albumId = keepPhotoTwo()

            source.allowOnly(1L)
            source.add(photo(3L))
            indexer.incrementalSync()

            indexedIds() shouldBe setOf(1L)
            assertPhotoTwoIsKept(albumId)
        }

    @Test fun `고른 사진을 늘리면 세대 번호가 같아도 색인에 들어온다`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            source.allowOnly(1L)
            indexer.incrementalSync()

            source.allowOnly(1L, 2L)
            indexer.incrementalSync()

            indexedIds() shouldBe setOf(1L, 2L)
        }

    @Test fun `권한 없이 첫 색인이 끝난 뒤 허용하면 색인이 찬다`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L)))
            source.allowOnly()
            indexer.populateIndex()

            source.allowAll()
            indexer.incrementalSync()

            indexedIds() shouldBe setOf(1L, 2L)
        }

    @Test fun `첫 색인이 사진을 읽는 사이에 허용해도 다음 맞추기에서 색인이 찬다`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L)))
            source.allowOnly()
            source.afterNextRead = { source.allowAll() }
            indexer.populateIndex()

            indexer.incrementalSync()

            indexedIds() shouldBe setOf(1L, 2L)
        }

    @Test fun `휴지통에 간 사진은 색인에서만 빠지고 되돌리면 그대로 돌아온다`() =
        runTest {
            val albumId = keepPhotoTwo()

            source.mutate(2L) { it.copy(isTrashed = true) }
            indexer.incrementalSync()
            indexedIds() shouldBe setOf(1L)
            assertPhotoTwoIsKept(albumId)

            source.mutate(2L) { it.copy(isTrashed = false) }
            indexer.incrementalSync()
            indexedIds() shouldBe setOf(1L, 2L)
            assertPhotoTwoIsKept(albumId)
        }

    @Test fun `휴지통에서 완전히 지워지면 즐겨찾기와 앨범에서 빠진다`() =
        runTest {
            val albumId = keepPhotoTwo()
            source.mutate(2L) { it.copy(isTrashed = true) }
            indexer.incrementalSync()

            source.delete(2L)
            indexer.incrementalSync()

            assertPhotoTwoIsGone(albumId)
        }

    @Test fun `지운 뒤 첫 색인 작업이 먼저 돌아도 색인과 즐겨찾기와 앨범에서 빠진다`() =
        runTest {
            val albumId = keepPhotoTwo()

            source.delete(2L)
            indexer.populateIndex()
            indexer.incrementalSync()

            indexedIds() shouldBe setOf(1L)
            assertPhotoTwoIsGone(albumId)
        }

    @Test fun `권한이 없는 동안 지워진 사진은 다시 허용하면 빠진다`() =
        runTest {
            val albumId = keepPhotoTwo()
            source.allowOnly()
            source.delete(2L)
            indexer.incrementalSync()
            assertPhotoTwoIsKept(albumId)

            source.allowAll()
            indexer.incrementalSync()

            assertPhotoTwoIsGone(albumId)
        }

    @Test fun `MediaStore 가 답하지 않으면 아무것도 바꾸지 않고 다음에 다시 맞춘다`() =
        runTest {
            val albumId = keepPhotoTwo()
            source.add(photo(3L))

            source.failsToAnswer = true
            indexer.incrementalSync() shouldBe false
            shouldThrow<IOException> { indexer.populateIndex() }
            indexedIds() shouldBe setOf(1L, 2L)
            assertPhotoTwoIsKept(albumId)

            source.failsToAnswer = false
            indexer.incrementalSync()
            indexedIds() shouldBe setOf(1L, 2L, 3L)
        }

    @Test fun `지워졌는지 물을 때만 실패해도 다음 맞추기에서 뺀다`() =
        runTest {
            val albumId = keepPhotoTwo()
            source.delete(2L)
            source.afterNextRead = { source.failsToAnswer = true }
            indexer.incrementalSync()
            assertPhotoTwoIsKept(albumId)

            source.failsToAnswer = false
            indexer.incrementalSync()
            assertPhotoTwoIsGone(albumId)
        }

    /** 사진 1, 2 를 색인하고 2 를 즐겨찾기, 앨범, 앨범의 표지에 넣는다. */
    private suspend fun keepPhotoTwo(): Long {
        source.setPhotos(listOf(photo(1L), photo(2L)))
        indexer.populateIndex()
        rule.db.favoriteDao().insert(FavoriteEntity(2L, 100L))
        val albumId = rule.db.albumDao().createAlbum("여행", 100L)
        rule.db.albumDao().addMembers(listOf(AlbumMemberEntity(albumId, 2L, 100L)))
        rule.db.albumDao().setCustomCover(albumId, 2L)
        return albumId
    }

    private suspend fun assertPhotoTwoIsKept(albumId: Long) = assertRecords(albumId, ids = listOf(2L), cover = 2L)

    private suspend fun assertPhotoTwoIsGone(albumId: Long) = assertRecords(albumId, ids = emptyList(), cover = null)

    private suspend fun assertRecords(
        albumId: Long,
        ids: List<Long>,
        cover: Long?,
    ) {
        rule.db
            .favoriteDao()
            .favoriteIdsFlow()
            .first() shouldContainExactlyInAnyOrder ids
        rule.db
            .albumDao()
            .membersFlow(albumId)
            .first()
            .map { it.mediaStoreId } shouldContainExactlyInAnyOrder ids
        rule.db
            .albumDao()
            .allAlbumsFlow()
            .first()
            .single()
            .customCoverMediaStoreId shouldBe cover
    }

    private suspend fun indexedIds() =
        rule.db
            .photoIndexDao()
            .allIdsForSync()
            .toSet()
}
