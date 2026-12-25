package com.zerokoo.gallery.app

import android.Manifest
import android.os.Build
import android.os.Process
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.R
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** 사진을 보다가 접고 편다. 화면이 켜진 채로 크기를 바꾸면 접고 펼 때처럼 액티비티가 다시 만들어진다. */
@RunWith(AndroidJUnit4::class)
class FoldTest {

    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    /** 빌린 권한으로는 테스트가 만든 사진만 보인다. 날짜로 이 사진을 알아본다. */
    private val photo = MediaStoreTestHelper.insertTestJpeg(takenAt = OffsetDateTime.parse("2001-02-03T12:00:00Z"))

    /** 권한을 정말로 주면 권한 없는 때를 보는 다른 테스트가 깨진다. 이렇게 빌린 권한은 돌려줄 수 있다. */
    @Before fun borrowPermission() = automation.adoptShellPermissionIdentity(
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_IMAGES else Manifest.permission.READ_EXTERNAL_STORAGE,
    )

    @After fun cleanup() {
        shell("wm size reset")
        automation.dropShellPermissionIdentity()
        MediaStoreTestHelper.delete(photo)
    }

    private fun find(node: AccessibilityNodeInfo?, matches: (AccessibilityNodeInfo) -> Boolean): AccessibilityNodeInfo? = when {
        node == null || matches(node) -> node
        else -> (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it), matches) }
    }

    private fun shownPhoto() = find(automation.rootInActiveWindow) { "2001" in "${it.contentDescription}" }

    private fun photoObservers() =
        shell("dumpsys content").lines().filter { "media/external/images/media" in it && "pid=${Process.myPid()} " in it }

    /** 액티비티가 새면 디버그 앱의 StrictMode 가 프로세스를 끝내 이 테스트도 함께 죽는다. */
    @Test fun the_photo_stays_and_nothing_leaks_when_folded_and_unfolded() = runBlocking<Unit> {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val shown = eventually(30.seconds) { shownPhoto().shouldNotBeNull() }
            generateSequence(shown) { it.parent }.first { it.isClickable }.performAction(AccessibilityNodeInfo.ACTION_CLICK) shouldBe true
            val back = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.back)
            repeat(3) {
                for ((width, height) in listOf(1848 to 1848, 1080 to 1920)) {
                    shell("wm size ${width}x$height")
                    eventually(20.seconds) {
                        scenario.onActivity { it.window.decorView.width shouldBe width }
                        find(automation.rootInActiveWindow) { it.contentDescription == back }.shouldNotBeNull()
                        shownPhoto().shouldNotBeNull()
                    }
                }
            }
            photoObservers() shouldHaveSize 1
        }
    }
}
