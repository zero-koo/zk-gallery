package com.zerokoo.gallery.data.indexer

import android.Manifest
import android.os.Build
import androidx.core.content.PermissionChecker
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto
import com.zerokoo.gallery.support.RemovableCard
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 다른 앱의 사진이 안 보이게 되거나 지워질 때 실제 MediaStore 로 맞춘 결과. */
@RunWith(AndroidJUnit4::class)
class UserRecordsSurviveTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val readPermission =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val scope = CoroutineScope(Dispatchers.IO)
    private val tokenFile = File(context.cacheDir, "token-${System.nanoTime()}.preferences_pb")
    private val indexer =
        PhotoIndexer(
            source = AndroidMediaStorePhotoSource(context),
            db,
            photoIndexDao = db.photoIndexDao(),
            favoriteDao = db.favoriteDao(),
            albumDao = db.albumDao(),
            generationToken = GenerationToken(PreferenceDataStoreFactory.create(scope = scope) { tokenFile }),
        )
    private val photos = mutableListOf<OtherAppPhoto>()
    private var card: RemovableCard? = null

    @After fun cleanup() {
        photos.forEach { it.delete() }
        card?.pullOut()
        db.close()
        scope.cancel()
        tokenFile.delete()
    }

    /** 허용한 권한은 프로세스를 죽이지 않고 되돌릴 수 없어, 허용하기 전과 뒤를 한 테스트에서 차례로 본다. */
    @Test fun records_outlive_everything_but_deletion() =
        runBlocking<Unit> {
            check(!hasAccess()) { "사진 권한이 이미 있다. 앱을 지우고 다시 돌린다." }
            val photo = keep(OtherAppPhoto.create())

            // 사진이 색인에서 빠지는 맞추기여야 예전의 잘못이 드러난다.
            val own = MediaStoreTestHelper.insertTestJpeg()
            try {
                indexer.incrementalSync()
            } finally {
                MediaStoreTestHelper.delete(own)
            }
            photo.assertAfterSync("권한 없음", indexed = false, kept = true)

            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, readPermission)
            withTimeout(10_000L) { while (!hasAccess()) delay(50L) }
            photo.assertAfterSync("허용", indexed = true, kept = true)

            photo.setTrashed(true)
            photo.assertAfterSync("휴지통", indexed = false, kept = true)
            photo.setTrashed(false)
            photo.assertAfterSync("되돌림", indexed = true, kept = true)

            photo.setPending(true)
            photo.assertAfterSync("쓰는 중", indexed = false, kept = true)
            photo.setPending(false)
            photo.assertAfterSync("다 씀", indexed = true, kept = true)

            val card = RemovableCard.create().also { card = it }
            val cardPhoto = keep(OtherAppPhoto.create(card.pictures))
            cardPhoto.assertAfterSync("카드의 사진", indexed = true, kept = true)
            card.unmount()
            cardPhoto.assertAfterSync("카드를 뺌", indexed = false, kept = true)
            card.mount()
            cardPhoto.assertAfterSync("카드를 다시 붙임", indexed = true, kept = true)

            photo.setTrashed(true)
            photo.assertAfterSync("다시 휴지통", indexed = false, kept = true)
            photo.delete()
            photo.assertAfterSync("완전히 지움", indexed = false, kept = false)
            cardPhoto.assertAfterSync("다른 사진을 지움", indexed = true, kept = true)

            card.pullOut()
            cardPhoto.assertAfterSync("카드를 뽑음", indexed = false, kept = true)
        }

    private suspend fun keep(photo: OtherAppPhoto): OtherAppPhoto {
        photos += photo
        db.favoriteDao().insert(FavoriteEntity(photo.id, 1L))
        val albumId = db.albumDao().createAlbum("여행", 1L)
        db.albumDao().addMembers(listOf(AlbumMemberEntity(albumId, photo.id, 1L)))
        db.tagDao().addMembers(listOf(TagMemberEntity(db.tagDao().create(TagPath("with/family")).id, photo.id)))
        return photo
    }

    private suspend fun OtherAppPhoto.assertAfterSync(
        step: String,
        indexed: Boolean,
        kept: Boolean,
    ) = withClue(step) {
        indexer.incrementalSync()
        withClue("색인") { (id in db.photoIndexDao().allIdsForSync()) shouldBe indexed }
        withClue("즐겨찾기") { (id in db.favoriteDao().allIds()) shouldBe kept }
        withClue("앨범") { (id in db.albumDao().referencedIds()) shouldBe kept }
        withClue("태그") { (id in db.tagDao().referencedIds()) shouldBe kept }
    }

    private fun hasAccess() = PermissionChecker.checkSelfPermission(context, readPermission) == PermissionChecker.PERMISSION_GRANTED
}
