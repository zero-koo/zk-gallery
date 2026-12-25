package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhotoIndexerMutationTest {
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

    @Test fun `incrementalSync re-upserts when DATE_MODIFIED changes for an existing id`() =
        runTest {
            source.setPhotos(listOf(photo(1L, dateTakenUtc = 100L, dateModifiedUtc = 1L)))
            indexer.populateIndex()

            // Google Photos in-place edit: same _ID, DATE_MODIFIED ticks (DATE_TAKEN often changes too)
            source.mutate(1L) { it.copy(dateTakenUtc = 999L, dateModifiedUtc = 2L) }
            indexer.incrementalSync()

            val row =
                rule.db
                    .photoIndexDao()
                    .rowsForSync()
                    .single()
            row.dateModified shouldBe 2L
        }

    @Test fun `incrementalSync re-upserts when BUCKET changes (carries DATE_MODIFIED tick)`() =
        runTest {
            source.setPhotos(listOf(photo(1L, dateModifiedUtc = 1L, bucketId = 10L)))
            indexer.populateIndex()

            source.mutate(1L) { it.copy(bucketId = 20L, dateModifiedUtc = 2L) }
            indexer.incrementalSync()

            val row =
                rule.db
                    .photoIndexDao()
                    .rowsForSync()
                    .single()
            row.dateModified shouldBe 2L
        }

    @Test fun `incrementalSync does not re-upsert when nothing changed`() =
        runTest {
            source.setPhotos(listOf(photo(1L, dateModifiedUtc = 1L, bucketId = 10L)))
            indexer.populateIndex()

            val before =
                rule.db
                    .photoIndexDao()
                    .rowsForSync()
                    .single()
            indexer.incrementalSync()
            val after =
                rule.db
                    .photoIndexDao()
                    .rowsForSync()
                    .single()

            before.dateModified shouldBe after.dateModified
        }
}
