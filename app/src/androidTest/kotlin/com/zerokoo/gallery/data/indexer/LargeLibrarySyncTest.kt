package com.zerokoo.gallery.data.indexer

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** SQLite 의 변수 한도는 기기의 버전마다 다르다. API 30 은 999 다. */
@RunWith(AndroidJUnit4::class)
class LargeLibrarySyncTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val tokenFile = File(context.cacheDir, "token-${System.nanoTime()}.preferences_pb")

    @After fun cleanup() {
        db.close()
        scope.cancel()
        tokenFile.delete()
    }

    @Test fun sync_finishes_when_50_000_photos_disappear_at_once() =
        runBlocking<Unit> {
            db.photoIndexDao().upsertAll(GONE_IDS.map { PhotoIndexEntity(it, 1L, 1L, 1L) })
            val indexer =
                PhotoIndexer(
                    source = AndroidMediaStorePhotoSource(context),
                    db,
                    photoIndexDao = db.photoIndexDao(),
                    favoriteDao = db.favoriteDao(),
                    albumDao = db.albumDao(),
                    generationToken = GenerationToken(PreferenceDataStoreFactory.create(scope = scope) { tokenFile }),
                )

            indexer.incrementalSync() shouldBe true

            db.photoIndexDao().allIdsForSync().count { it in GONE_IDS } shouldBe 0
        }

    @Test fun removing_50_000_photos_from_an_album_finishes() =
        runBlocking<Unit> {
            val albumId = db.albumDao().createAlbum("여행", 1L)
            db.albumDao().addMembers(GONE_IDS.map { AlbumMemberEntity(albumId, it, 1L) })

            db.albumDao().removeMembers(albumId, GONE_IDS.toList())

            db
                .albumDao()
                .membersFlow(albumId)
                .first()
                .map { it.mediaStoreId } shouldBe emptyList()
        }

    private companion object {
        /** MediaStore 가 줄 수 없는 id. */
        val GONE_IDS = 5_000_000_000L until 5_000_050_000L
    }
}
