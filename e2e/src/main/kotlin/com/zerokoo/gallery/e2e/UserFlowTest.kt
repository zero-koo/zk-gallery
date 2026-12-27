package com.zerokoo.gallery.e2e

import android.content.ContentUris
import android.net.Uri
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.temporal.ChronoUnit
import java.util.regex.Pattern

private const val GALLERY = "com.zerokoo.gallery"

/**
 * 사용자가 하는 일 넷을 설치한 앱에서 처음부터 끝까지 따라간다. 갈래와 경계는 화면 테스트가 본다.
 * 앱의 것은 `testTag` 로, 시스템의 창은 단추의 id 로, 앨범은 테스트가 지은 이름으로 찾는다.
 */
@Suppress("LateinitUsage") // 사진은 @Before 에서 넣는다. 만들면서 넣다가 실패하면 @After 가 돌지 않아 사진이 남는다.
@RunWith(AndroidJUnit4::class)
class UserFlowTest {
    /** 자정에 돌아도 1초 앞의 사진이 같은 날에 있다. */
    private val now = OffsetDateTime.now().run { maxOf(this, truncatedTo(ChronoUnit.DAYS).plusSeconds(1)) }
    private val photos = mutableListOf<Photo>()
    private lateinit var first: Photo
    private lateinit var second: Photo

    /** 권한까지 처음 설치한 것과 같아진다. */
    @Before fun forgetEverything() {
        val answer = shell("pm clear $GALLERY")
        check("Success" in answer) { "앱의 자료를 지우지 못했다: $answer" }
    }

    /** 가장 최근 사진 둘이라, 기기에 다른 사진이 있어도 격자의 맨 앞에 이어서 놓인다. */
    @Before fun insertNewest() {
        first = insert(now)
        second = insert(now.minusSeconds(1))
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
        // 격자의 목록이 다 와야 옆 사진이 있고, 사진 띠는 그때 나온다.
        Screen.waitFor(By.res("filmstrip"))
        Screen.swipeLeft(first.inViewer)
        Screen.waitFor(second.inViewer)
        Screen.waitUntilGone(first.inViewer)
    }

    @Test fun trashAndRestore() {
        allowPhotos()
        openGallery()
        Screen.waitFor(second.inGrid)
        // 구글 플레이가 없는 기기는 산 적이 없으므로 광고가 있다.
        Screen.waitFor(By.res("ad"))
        select(first)
        Screen.tap(By.res("move-to-trash"))
        agreeToSystem()
        Screen.waitFor(second.inGrid)
        Screen.waitUntilGone(first.inGrid)

        Screen.tap(By.res("more"))
        Screen.tap(By.res("more-Trash"))
        Screen.waitFor(first.inGrid)
        Screen.waitUntilGone(second.inGrid)
        Screen.tap(first.inGrid)
        Screen.tap(By.res("restore"))
        agreeToSystem()
        Screen.waitFor(By.res("tab-Photos"))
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
        Screen.type(By.res("name"), name)
        // 앱이 쓴 이름을 받아들이기 전에 친 엔터는 버려진다.
        Screen.waitFor(By.res("name-confirm").enabled(true))
        Screen.pressEnter(By.res("name"))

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
        Screen.waitFor(dayBefore.inGrid)
        Screen.tap(By.res("tab-Calendar"))
        Screen.tap(By.res("day-${first.date}"))

        Screen.waitFor(first.inGrid)
        Screen.waitFor(second.inGrid)
        Screen.waitUntilGone(dayBefore.inGrid)
    }

    private fun insert(takenAt: OffsetDateTime) =
        Photo(MediaStoreTestHelper.insertTestJpeg(takenAt = takenAt), takenAt.toLocalDate()).also { photos += it }

    private fun openGallery() = shell("am start -W -n $GALLERY/.app.MainActivity")

    private fun allowPhotos() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "READ_MEDIA_IMAGES" else "READ_EXTERNAL_STORAGE"
        shell("pm grant $GALLERY android.permission.$permission")
    }

    private fun select(photo: Photo) {
        Screen.tap(By.res("select"))
        // 고르기 전에 누르면 사진이 열린다.
        Screen.waitFor(By.res("end-selection"))
        Screen.tap(photo.inGrid)
    }

    /** 앱이 사진을 바꿔도 되는지 MediaProvider 가 묻는 창. 떠 있는 동안에는 앱의 것이 보이지 않아, 사라진 것은 앱이 돌아온 뒤에 본다. */
    private fun agreeToSystem() = Screen.tap(By.res("android:id/button1"))
}

/** 이 테스트가 넣은 사진 한 장과, 화면마다 그것을 알아보는 표시. */
private class Photo(
    val uri: Uri,
    val date: LocalDate,
) {
    private val id = ContentUris.parseId(uri)
    val inGrid: BySelector get() = By.res("photo-$id")
    val inViewer: BySelector get() = By.res("viewer-photo-$id")
}
