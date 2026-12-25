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
class PhotoIndexerGenerationTokenTest {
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

    @Test fun `incrementalSync returns false when generation token matches last`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            indexer.populateIndex()
            val changed = indexer.incrementalSync()
            changed shouldBe false
        }

    @Test fun `incrementalSync returns true when generation advanced and something changed`() =
        runTest {
            source.setPhotos(listOf(photo(1L)))
            indexer.populateIndex()
            source.add(photo(2L))
            val changed = indexer.incrementalSync()
            changed shouldBe true
        }

    @Test fun `incrementalSync returns false when generation advanced but row content identical`() =
        runTest {
            source.setPhotos(listOf(photo(1L, dateModifiedUtc = 1L)))
            indexer.populateIndex()
            // setPhotos with identical content — generation ticks but no row diff
            source.setPhotos(listOf(photo(1L, dateModifiedUtc = 1L)))
            val changed = indexer.incrementalSync()
            changed shouldBe false
        }
}
