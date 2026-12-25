package com.zerokoo.gallery.data.repository

import android.app.Application
import android.content.pm.ProviderInfo
import androidx.core.net.toUri
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.assertions.withClue
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.ZoneOffset

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class OpenedPhotosTest {
    @get:Rule
    val room = InMemoryRoomRule()

    private val app = ApplicationProvider.getApplicationContext<Application>()

    /** 이 앱이 볼 수 있는 사진은 7번 하나다. */
    private val source = FakeMediaStorePhotoSource().apply { setPhotos(listOf(photo(7))) }
    private val opened by lazy {
        OpenedPhotos(app, PhotoRepositoryImpl(source, room.db.favoriteDao(), DefaultTimeProvider, flowOf(ZoneOffset.UTC)))
    }

    @Test
    fun `a photo this app can see opens as the photo on the device`() =
        runTest {
            for (address in listOf(
                "external/images/media/7",
                "external_primary/images/media/7",
                "6bed-0bfc/images/media/7",
                "external/file/7",
            )) {
                withClue(address) { opened.find("content://media/$address".toUri()) shouldBe OpenedPhoto.OnDevice(7) }
            }
        }

    @Test
    fun `an address that only looks like the photo on the device is a borrowed one`() =
        runTest {
            val lookalikes =
                listOf(
                    "media/external/images/media/8",
                    "media/internal/images/media/7",
                    "media/external/images/media/7/thumbnail",
                    "media/external/images/media",
                    "media/external/video/media/7",
                    "media/picker/0/com.android.providers.media.photopicker/media/7",
                    "10@media/external/images/media/7",
                    "other.app/external/images/media/7",
                )
            for (address in lookalikes) {
                val uri = "content://$address".toUri()
                withClue(address) { opened.find(uri) shouldBe OpenedPhoto.Borrowed(uri) }
            }
        }

    @Test
    fun `this app's own places are never opened`() =
        runTest {
            shadowOf(app.packageManager).addOrUpdateProvider(
                ProviderInfo().apply {
                    packageName = app.packageName
                    name = "Own"
                    authority = "own.files"
                },
            )
            for (address in listOf("own.files/databases/gallery.db", "0@own.files/databases/gallery.db", "x@0@own.files/a")) {
                withClue(address) { opened.find("content://$address".toUri()) shouldBe OpenedPhoto.Unopenable }
            }
        }
}
