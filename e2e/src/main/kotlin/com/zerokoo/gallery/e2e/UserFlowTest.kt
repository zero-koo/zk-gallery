package com.zerokoo.gallery.e2e

import android.content.ContentUris
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.OffsetDateTime
import java.util.regex.Pattern

private const val GALLERY = "com.zerokoo.gallery"

/** 화면 너비에서 손가락이 지나가는 만큼. */
private const val SWIPE_PART = 0.8f

/**
 * 사용자가 하는 일 넷을 설치한 앱에서 처음부터 끝까지 따라간다. 갈래와 경계는 화면 테스트가 본다.
 * 앱의 것은 `testTag` 로, 시스템의 창은 단추의 id 로 찾는다.
 */
@RunWith(AndroidJUnit4::class)
class UserFlowTest {
    private val now = OffsetDateTime.now()
    private val photos = mutableListOf<Photo>()

    /** 가장 최근 사진 둘. 기기에 다른 사진이 있어도 격자의 맨 앞에 이어서 놓인다. */
    private val first = insert(now)
    private val second = insert(now.minusSeconds(1))

    /** 권한까지 처음 설치한 것과 같아진다. */
    @Before fun forgetEverything() {
        val answer = shell("pm clear $GALLERY")
        check("Success" in answer) { "앱의 자료를 지우지 못했다: $answer" }
    }

    @After fun deletePhotos() = photos.forEach { MediaStoreTestHelper.delete(it.uri) }

    /** 창이 사라진 것까지 봐야 늦게 닫힌 앱이 다음 테스트를 가리지 않는다. */
    @After fun closeGallery() {
        shell("am force-stop $GALLERY")
        Screen.waitUntilGone(By.pkg(GALLERY))
    }

    @Test fun allowPhotosAndSwipe() {
        openGallery()
        Screen.tap(By.res("guide-action"))
        // 안드로이드 14 부터는 고른 사진만 허용하는 단추가 따로 있다.
        Screen.tap(By.res(Pattern.compile(""".*:id/permission_allow_(all_)?button""")))

        Screen.tap(first.inGrid)
        Screen.waitFor(first.inViewer)
        Screen.waitUntilGone(first.inGrid)
        Screen.waitFor(first.inViewer).swipe(Direction.LEFT, SWIPE_PART)
        Screen.waitFor(second.inViewer)
        Screen.waitUntilGone(first.inViewer)
    }

    @Test fun trashAndRestore() {
        allowPhotos()
        openGallery()
        Screen.waitFor(second.inGrid)
        select(first)
        Screen.tap(By.res("move-to-trash"))
        agreeToSystem()
        Screen.waitUntilGone(first.inGrid)
        Screen.waitFor(second.inGrid)

        Screen.tap(By.res("more"))
        Screen.tap(By.res("more-Trash"))
        Screen.waitUntilGone(second.inGrid)
        Screen.tap(first.inGrid)
        Screen.tap(By.res("restore"))
        agreeToSystem()
        Screen.waitUntilGone(first.inGrid)

        Screen.tap(By.res("tab-Photos"))
        Screen.waitFor(second.inGrid)
        Screen.waitFor(first.inGrid)
    }

    @Test fun addToNewAlbum() {
        val name = "e2e"
        allowPhotos()
        openGallery()
        Screen.tap(By.res("tab-Albums"))
        Screen.tap(By.res("new-album"))
        Screen.waitFor(By.res("album-name")).text = name
        Screen.tap(By.res("album-name-confirm"))

        // 새 앨범은 비어 있다. 안내의 단추가 사진으로 데려간다.
        Screen.tap(By.res("guide-action"))
        select(first)
        Screen.tap(By.res("add-to-album"))
        Screen.tap(By.text(name))
        Screen.waitUntilGone(By.text(name))
        // 앨범에 넣은 뒤에도 고른 것이 남아 메뉴가 없다.
        Screen.tap(By.res("end-selection"))
        Screen.tap(By.res("tab-Albums"))

        Screen.waitUntilGone(second.inGrid)
        Screen.waitFor(first.inGrid)
    }

    @Test fun openDay() {
        val dayBefore = insert(now.minusDays(1))
        allowPhotos()
        openGallery()
        Screen.tap(By.res("tab-Calendar"))
        Screen.tap(By.res("day-${first.date}"))

        Screen.waitFor(first.inGrid)
        Screen.waitFor(second.inGrid)
        Screen.waitUntilGone(dayBefore.inGrid)
    }

    private fun insert(takenAt: OffsetDateTime) = Photo(takenAt).also { photos += it }

    private fun openGallery() = shell("am start -W -n $GALLERY/.app.MainActivity")

    private fun allowPhotos() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "READ_MEDIA_IMAGES" else "READ_EXTERNAL_STORAGE"
        shell("pm grant $GALLERY android.permission.$permission")
    }

    private fun select(photo: Photo) {
        Screen.tap(By.res("select"))
        Screen.tap(photo.inGrid)
        Screen.waitFor(photo.inGrid.checked(true))
    }

    /** 앱이 사진을 바꿔도 되는지 MediaProvider 가 묻는 창. */
    private fun agreeToSystem() = Screen.tap(By.res("android:id/button1"))
}

/** 이 테스트가 넣은 사진 한 장과, 화면마다 그것을 알아보는 표시. */
private class Photo(
    takenAt: OffsetDateTime,
) {
    val uri: Uri = MediaStoreTestHelper.insertTestJpeg(takenAt = takenAt)
    val date: LocalDate = takenAt.toLocalDate()
    private val id = ContentUris.parseId(uri)
    val inGrid: BySelector get() = By.res("photo-$id")
    val inViewer: BySelector get() = By.res("viewer-photo-$id")
}
