package com.zerokoo.gallery.data.mediastore

import android.Manifest
import android.app.Application
import android.content.ContentValues
import android.os.Build
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE])
class AndroidMediaStorePhotoSourceTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()
    private val resolver = context.contentResolver
    private val source = AndroidMediaStorePhotoSource(context)

    @Test
    fun `queryRowsForSync returns slim projection for every image`() =
        runTest {
            insertImage(id = 1L, dateTaken = 1_700_000_000_000L, dateModifiedSec = 1_700_000_001L, bucketId = 10L)
            insertImage(id = 2L, dateTaken = 1_700_000_002_000L, dateModifiedSec = 1_700_000_003L, bucketId = 11L)
            val rows = source.queryRowsForSync().shouldNotBeNull()
            rows.map { it.mediaStoreId } shouldContainExactlyInAnyOrder listOf(1L, 2L)
            val r1 = rows.first { it.mediaStoreId == 1L }
            r1.photo.dateTakenUtc shouldBe 1_700_000_000_000L
            // DATE_MODIFIED is stored as seconds, normalized to millis by our cursor reader.
            r1.photo.dateModifiedUtc shouldBe 1_700_000_001_000L
            r1.bucketId shouldBe 10L
        }

    @Test
    fun `getById returns full Photo for an existing id`() =
        runTest {
            insertImage(id = 42L, dateTaken = 1L, dateModifiedSec = 0L, displayName = "selfie.jpg")
            val photo = source.getById(42L)
            photo.shouldNotBeNull()
            photo.displayName shouldBe "selfie.jpg"
            photo.dateTakenUtc shouldBe 1L
        }

    @Test
    fun `찍은 때가 없거나 0 이면 고친 때를 쓰고 둘 다 없으면 모른다`() =
        runTest {
            insertImage(id = 1L, dateTaken = 0L, dateModifiedSec = 1_700_000_000L)
            insertImage(id = 2L, dateTaken = null, dateModifiedSec = 1_700_000_000L)
            insertImage(id = 3L, dateTaken = 0L, dateModifiedSec = 0L)
            val expected = mapOf(1L to 1_700_000_000_000L, 2L to 1_700_000_000_000L, 3L to null)

            source.queryRowsForSync().shouldNotBeNull().associate { it.mediaStoreId to it.photo.dateTakenUtc } shouldBe expected
            expected.keys.associateWith { source.getById(it)?.dateTakenUtc } shouldBe expected
        }

    @Test
    fun `1970년보다 앞선 찍은 때는 그대로 둔다`() =
        runTest {
            insertImage(id = 1L, dateTaken = -86_400_000L, dateModifiedSec = 1_700_000_000L)
            source.getById(1L)?.dateTakenUtc shouldBe -86_400_000L
        }

    @Test
    fun `getById returns null when id is missing`() =
        runTest {
            source.getById(999L) shouldBe null
        }

    @Test
    fun `queryTrashed returns only trashed images`() =
        runTest {
            insertImage(id = 1L, dateTaken = null, dateModifiedSec = 0L, isTrashed = false)
            insertImage(id = 2L, dateTaken = null, dateModifiedSec = 0L, isTrashed = true)
            insertImage(id = 3L, dateTaken = null, dateModifiedSec = 0L, isTrashed = true)
            source.queryTrashed().shouldNotBeNull().map { it.photo.mediaStoreId } shouldContainExactlyInAnyOrder listOf(2L, 3L)
        }

    @Test
    fun `일부만 허용하면 안 보이는 사진을 지워졌다고 하지 않는다`() =
        runTest {
            grant(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
            source.queryDeletedIds(listOf(1L)) shouldBe null

            grant(Manifest.permission.READ_MEDIA_IMAGES)
            source.queryDeletedIds(listOf(1L)) shouldBe setOf(1L)
        }

    private fun grant(permission: String) = shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(permission)

    private fun insertImage(
        id: Long,
        dateTaken: Long?,
        dateModifiedSec: Long,
        bucketId: Long = 1L,
        displayName: String = "img_$id.jpg",
        isTrashed: Boolean = false,
    ) {
        val values =
            ContentValues().apply {
                put(MediaStore.Images.Media._ID, id)
                put(MediaStore.Images.Media.DATE_TAKEN, dateTaken)
                put(MediaStore.Images.Media.DATE_MODIFIED, dateModifiedSec)
                put(MediaStore.Images.Media.BUCKET_ID, bucketId)
                put(MediaStore.Images.Media.BUCKET_DISPLAY_NAME, "Bucket-$bucketId")
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.WIDTH, 1920)
                put(MediaStore.Images.Media.HEIGHT, 1080)
                put(MediaStore.Images.Media.SIZE, 2_500_000L)
                put(MediaStore.Images.Media.ORIENTATION, 0)
                put(MediaStore.Images.Media.IS_TRASHED, if (isTrashed) 1 else 0)
            }
        resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
    }
}
