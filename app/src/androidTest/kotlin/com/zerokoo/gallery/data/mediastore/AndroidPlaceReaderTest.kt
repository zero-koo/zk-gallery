package com.zerokoo.gallery.data.mediastore

import android.Manifest.permission.ACCESS_MEDIA_LOCATION
import android.content.ContentUris
import android.media.ExifInterface
import android.os.Build
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.core.permission.fullAccessPermission
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import io.kotest.matchers.types.shouldBeInstanceOf
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** 앱이 만든 사진은 권한이 없어도 가리지 않으므로, 모두 다른 앱의 사진으로 본다. */
@RunWith(AndroidJUnit4::class)
class AndroidPlaceReaderTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val reader = AndroidPlaceReader(context)
    private val seePhotos = fullAccessPermission(Build.VERSION.SDK_INT)
    private val photos = mutableListOf<OtherAppPhoto>()

    @After fun cleanup() {
        photos.forEach { it.delete() }
    }

    /** 사진 권한을 정말로 주면 되돌릴 수 없어 다른 테스트가 깨진다. 셸의 권한을 잠시 빌린다. */
    private fun seeingPhotos(block: suspend () -> Unit) {
        instrumentation.uiAutomation.adoptShellPermissionIdentity(seePhotos)
        try { runBlocking { block() } } finally { instrumentation.uiAutomation.dropShellPermissionIdentity() }
    }

    /** API 30 의 셸에는 이 권한이 없어 빌릴 수 없다. */
    private fun permitPlaces() {
        instrumentation.uiAutomation.grantRuntimePermission(context.packageName, ACCESS_MEDIA_LOCATION)
        runBlocking { withTimeout(10_000L) { while (!reader.isPermitted()) delay(50L) } }
    }

    private fun photo(vararg exif: Pair<String, String>): Long {
        val own = MediaStoreTestHelper.insertTestJpeg()
        try {
            MediaStoreTestHelper.resolver.openFileDescriptor(own, "rw")!!.use { file ->
                ExifInterface(file.fileDescriptor).run {
                    exif.forEach { (tag, value) -> setAttribute(tag, value) }
                    saveAttributes()
                }
            }
            return OtherAppPhoto.copyOf(own).also { photos += it }.id
        } finally {
            MediaStoreTestHelper.delete(own)
        }
    }

    private fun photoAt(latitude: String, longitude: String) = photo(
        ExifInterface.TAG_GPS_LATITUDE to latitude, ExifInterface.TAG_GPS_LATITUDE_REF to "S",
        ExifInterface.TAG_GPS_LONGITUDE to longitude, ExifInterface.TAG_GPS_LONGITUDE_REF to "E",
    )

    /** 허용한 권한은 프로세스를 죽이지 않고 되돌릴 수 없어, 허용하기 전과 뒤를 한 테스트에서 차례로 본다. */
    @Test fun a_hidden_place_is_told_apart_from_a_missing_one() {
        check(!reader.isPermitted()) { "찍은 곳의 권한이 이미 있다. 앱을 지우고 다시 돌린다." }
        val placed = photoAt("10/1,30/1,0/1", "20/1,15/1,0/1")
        val zero = photoAt("0/1,0/1,0/1", "0/1,0/1,0/1")
        val plain = photo()
        seeingPhotos {
            reader.read(placed) shouldBe PlaceReading.NotPermitted
            reader.read(plain) shouldBe PlaceReading.NotPermitted
            placeInPlainFile(placed) shouldBe null
        }

        permitPlaces()
        seeingPhotos {
            val place = reader.read(placed).shouldBeInstanceOf<PlaceReading.Found>().place
            place.latitude shouldBe (-10.5 plusOrMinus 1e-6)
            place.longitude shouldBe (20.25 plusOrMinus 1e-6)
            reader.read(zero) shouldBe PlaceReading.NoPlace
            reader.read(plain) shouldBe PlaceReading.NoPlace
            reader.read(NO_SUCH_PHOTO) shouldBe PlaceReading.Unreadable
        }
    }

    /** 원본을 달라고 하지 않고 열었을 때. */
    private fun placeInPlainFile(id: Long) =
        context.contentResolver.openFileDescriptor(ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id), "r")!!.use {
            ExifInterface(it.fileDescriptor).run {
                exifPlace(
                    getAttribute(ExifInterface.TAG_GPS_LATITUDE), getAttribute(ExifInterface.TAG_GPS_LATITUDE_REF),
                    getAttribute(ExifInterface.TAG_GPS_LONGITUDE), getAttribute(ExifInterface.TAG_GPS_LONGITUDE_REF),
                )
            }
        }

    private companion object {
        const val NO_SUCH_PHOTO = 5_000_000_000L
    }
}
