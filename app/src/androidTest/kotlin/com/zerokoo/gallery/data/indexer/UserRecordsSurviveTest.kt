package com.zerokoo.gallery.data.indexer

import android.Manifest
import android.os.Build
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 다른 앱의 사진이 안 보이게 되거나 지워질 때 실제 MediaStore 로 맞춘 결과. */
@RunWith(AndroidJUnit4::class)
class UserRecordsSurviveTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val tokenFile = File(context.cacheDir, "token-${System.nanoTime()}.preferences_pb")
    private val indexer = PhotoIndexer(
        AndroidMediaStorePhotoSource(context), db, db.photoIndexDao(), db.favoriteDao(), db.albumDao(),
        GenerationToken(PreferenceDataStoreFactory.create(scope = scope) { tokenFile }),
    )
    private lateinit var photo: OtherAppPhoto
    private var albumId = 0L

    @Before fun keepPhoto() = runBlocking {
        photo = OtherAppPhoto.create()
        db.favoriteDao().insert(FavoriteEntity(photo.id, 1L))
        albumId = db.albumDao().createAlbum("여행", 1L)
        db.albumDao().addMembers(listOf(AlbumMemberEntity(albumId, photo.id, 1L)))
    }

    @After fun cleanup() {
        photo.delete()
        db.close()
        scope.cancel()
        tokenFile.delete()
    }

    /** 허용한 권한은 프로세스를 죽이지 않고 되돌릴 수 없어, 허용하기 전과 뒤를 한 테스트에서 차례로 본다. */
    @Test fun records_outlive_missing_access_and_trash_but_not_deletion() = runBlocking {
        if (!hasAccess()) {
            // 사진이 색인에서 빠지는 맞추기여야 예전의 잘못이 드러난다.
            val own = MediaStoreTestHelper.insertTestJpeg()
            indexer.incrementalSync()
            MediaStoreTestHelper.delete(own)
            indexer.incrementalSync()
            assertState(indexed = false, kept = true)

            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, readPermission)
        }
        indexer.incrementalSync()
        assertState(indexed = true, kept = true)

        photo.setTrashed(true)
        indexer.incrementalSync()
        assertState(indexed = false, kept = true)

        photo.setTrashed(false)
        indexer.incrementalSync()
        assertState(indexed = true, kept = true)

        photo.setPending(true)
        indexer.incrementalSync()
        assertState(indexed = false, kept = true)

        photo.setPending(false)
        photo.setTrashed(true)
        indexer.incrementalSync()
        photo.delete()
        indexer.incrementalSync()
        assertState(indexed = false, kept = false)
    }

    private suspend fun assertState(indexed: Boolean, kept: Boolean) {
        (photo.id in db.photoIndexDao().allIdsForSync()) shouldBe indexed
        (photo.id in db.favoriteDao().favoriteIdsFlow().first()) shouldBe kept
        (photo.id in db.albumDao().memberIdsFlow(albumId).first()) shouldBe kept
    }

    private val readPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES
        else Manifest.permission.READ_EXTERNAL_STORAGE

    private fun hasAccess() =
        context.checkSelfPermission(readPermission) == android.content.pm.PackageManager.PERMISSION_GRANTED
}
