package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexerOrphanReaperTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val token =
        GenerationToken(
            PreferenceDataStoreFactory.create(
                scope = TestScope(UnconfinedTestDispatcher()),
            ) { tokenFile },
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

    @Test fun `incrementalSync reaps favorites referencing deleted photos`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            indexer.populateIndex()
            rule.db.favoriteDao().insert(FavoriteEntity(1L, 100L))
            rule.db.favoriteDao().insert(FavoriteEntity(2L, 100L))

            source.delete(2L)
            indexer.incrementalSync()

            rule.db
                .favoriteDao()
                .favoriteIdsFlow()
                .first() shouldContainExactlyInAnyOrder listOf(1L)
        }

    @Test fun `incrementalSync reaps album_members referencing deleted photos`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            indexer.populateIndex()
            val albumId = rule.db.albumDao().createAlbum("Test", 100L)
            rule.db.albumDao().addMembers(
                listOf(
                    AlbumMemberEntity(albumId, 1L, 1L),
                    AlbumMemberEntity(albumId, 2L, 1L),
                    AlbumMemberEntity(albumId, 3L, 1L),
                ),
            )

            source.delete(2L)
            indexer.incrementalSync()

            rule.db
                .albumDao()
                .membersFlow(albumId)
                .first()
                .map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 3L)
        }

    @Test fun `only photos proven deleted leave their tags, and the tag stays`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L), photo(3L)))
            indexer.populateIndex()
            val tagId =
                rule.db
                    .tagDao()
                    .create(TagPath("with/family"))
                    .id
            rule.db.tagDao().addMembers((1L..3L).map { TagMemberEntity(tagId, it) })

            source.mutate(1L) { it.copy(isTrashed = true) }
            indexer.incrementalSync()
            source.allowOnly(3L)
            source.delete(2L)
            indexer.incrementalSync()
            rule.db.tagDao().referencedIds() shouldContainExactlyInAnyOrder listOf(1L, 2L, 3L)

            source.allowAll()
            indexer.incrementalSync()
            rule.db.tagDao().referencedIds() shouldContainExactlyInAnyOrder listOf(1L, 3L)

            source.delete(1L)
            source.delete(3L)
            indexer.incrementalSync()
            rule.db.tagDao().referencedIds() shouldBe emptyList()
            rule.db
                .tagDao()
                .allTagsFlow()
                .first()
                .map { it.path } shouldContainExactlyInAnyOrder listOf("with", "with/family")
        }

    @Test fun `incrementalSync nulls a custom cover that points to a deleted photo`() =
        runTest {
            source.setPhotos(listOf(photo(1L), photo(2L)))
            indexer.populateIndex()
            val albumId = rule.db.albumDao().createAlbum("Test", 100L)
            rule.db.albumDao().setCustomCover(albumId, 2L)

            source.delete(2L)
            indexer.incrementalSync()

            rule.db
                .albumDao()
                .allAlbumsFlow()
                .first()
                .single()
                .customCoverMediaStoreId shouldBe null
        }
}
