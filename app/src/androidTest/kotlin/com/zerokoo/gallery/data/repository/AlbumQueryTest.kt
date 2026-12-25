package com.zerokoo.gallery.data.repository

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.model.AlbumKey
import com.zerokoo.gallery.data.model.AlbumKind
import com.zerokoo.gallery.data.model.AlbumPhotos
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** 실제 MediaStore 의 폴더로 만든 기기 앨범과, 거기서 고른 사진으로 만든 내 앨범. */
@RunWith(AndroidJUnit4::class)
class AlbumQueryTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java).build()
    private val source = AndroidMediaStorePhotoSource(context)
    private val repo = AlbumRepositoryImpl(source, db.albumDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC))
    private val uris = (1..3).map { MediaStoreTestHelper.insertTestJpeg(takenAt = OffsetDateTime.parse("2026-01-0${it}T12:00:00+09:00")) }
    private val ids = uris.map { it.lastPathSegment!!.toLong() }

    @After fun cleanup() {
        uris.forEach { shell("content delete --uri $it") }
        db.close()
    }

    private fun AlbumPhotos.ids() = photos.months.flatMap { it.photos }.map { it.mediaStoreId }

    @Test
    fun a_folder_is_an_album_with_its_name_and_photos() =
        runBlocking<Unit> {
            val album =
                repo
                    .albumsFlow()
                    .first()
                    .firstOrNull { it.name == "zk-gallery-tests" }
                    .shouldNotBeNull()
            val photos = repo.photosFlow(album.key).first()
            photos.ids() shouldContainAll ids
            photos.ids().size shouldBe album.count
            album.cover?.mediaStoreId shouldBe photos.ids().first()
        }

    @Test
    fun a_photo_leaves_its_album_while_trashed_and_for_good_when_deleted() =
        runBlocking<Unit> {
            val key = AlbumKey(AlbumKind.Manual, repo.createAlbum("여행"))
            repo.addToAlbum(key.id, ids)
            repo.setCustomCover(key.id, ids[0])

            suspend fun now() = repo.photosFlow(key).first().let { Triple(it.ids(), it.album?.count, it.album?.cover?.mediaStoreId) }
            now() shouldBe Triple(ids.reversed(), 3, ids[0])

            shell("content update --uri ${uris[0]} --bind is_trashed:i:1")
            now() shouldBe Triple(listOf(ids[2], ids[1]), 2, ids[2])
            shell("content update --uri ${uris[0]} --bind is_trashed:i:0")
            now() shouldBe Triple(ids.reversed(), 3, ids[0])

            shell("content delete --uri ${uris[0]}")
            now() shouldBe Triple(listOf(ids[2], ids[1]), 2, ids[2])

            repo.deleteAlbum(key.id)
            source.queryRowsForSync().shouldNotBeNull().map { it.mediaStoreId } shouldContainAll ids.drop(1)
        }
}
