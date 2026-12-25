package com.zerokoo.gallery.feature.viewer

import android.Manifest
import android.os.Build
import android.os.Process
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.R
import com.zerokoo.gallery.app.MainActivity
import com.zerokoo.gallery.support.MediaStoreTestHelper
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.OffsetDateTime
import kotlin.time.Duration.Companion.seconds

/** 사진을 보다가 접고 편다. 화면이 켜진 채로 크기를 바꾸면 접고 펼 때처럼 액티비티가 다시 만들어진다. */
@RunWith(AndroidJUnit4::class)
class FoldTest {
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation

    /** 막 찍은 사진은 격자의 맨 앞에 놓인다. 날짜로 이 사진을 알아본다. */
    private val takenAt = OffsetDateTime.now()
    private val photo = MediaStoreTestHelper.insertTestJpeg(takenAt = takenAt)

    /** 허용한 것은 되돌릴 수 없어, 권한 없는 때를 보는 UserRecordsSurviveTest 보다 뒤에 돌아야 한다. 테스트는 클래스의 전체 이름 차례로 돈다. */
    @Before fun allowPhotos() =
        automation.grantRuntimePermission(
            InstrumentationRegistry.getInstrumentation().targetContext.packageName,
            if (Build.VERSION.SDK_INT >=
                Build.VERSION_CODES.TIRAMISU
            ) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            },
        )

    @After fun cleanup() {
        shell("wm size reset")
        MediaStoreTestHelper.delete(photo)
    }

    private fun find(
        node: AccessibilityNodeInfo?,
        matches: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? =
        if (node == null || matches(node)) {
            node
        } else {
            (0 until node.childCount).firstNotNullOfOrNull { find(node.getChild(it), matches) }
        }

    private fun shownPhoto(root: AccessibilityNodeInfo? = automation.rootInActiveWindow) =
        find(root) { node ->
            val date = Regex("""\d+""").findAll("${node.contentDescription}").map { it.value.toInt() }.toList()
            takenAt.year in date && takenAt.dayOfMonth in date
        }

    /** 사진을 못 찾은 까닭이 빈 트리인지, 다른 창인지, 사진 없는 격자인지 실패한 기록에서 가린다. */
    private fun describe(node: AccessibilityNodeInfo?): String =
        if (node == null) {
            "없음"
        } else {
            "${node.packageName}/${node.className} ${node.text ?: node.contentDescription ?: ""}" +
                (0 until node.childCount).joinToString(prefix = "[", postfix = "]") { describe(node.getChild(it)) }
        }

    /** 트리에 사진이 없었는지, 시스템이 기억해 둔 옛 트리를 주었는지 가린다. 되살리지 못한 실패(zk-gallery#47)의 까닭을 찾는 데 쓴다. */
    private fun readAgain(): String {
        val cleared = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE && automation.clearCache()
        val root = automation.rootInActiveWindow
        val focus = shell("dumpsys window").lines().filter { "mCurrentFocus" in it }.map { it.trim() }
        return "옛 트리를 비웠나: $cleared, 다시 읽은 트리에 사진이 있나: ${shownPhoto(root) != null}, 초점: $focus, 트리: ${describe(root)}"
    }

    private fun photoObservers() =
        shell("dumpsys content").lines().filter { "media/external/images/media" in it && "pid=${Process.myPid()} " in it }

    /** 액티비티가 새면 디버그 앱이 스스로 죽어([com.zerokoo.gallery.app.ClosedActivities]) 이 테스트도 함께 죽는다. */
    @Test fun the_photo_stays_and_nothing_leaks_when_folded_and_unfolded() =
        runBlocking<Unit> {
            ActivityScenario.launch(MainActivity::class.java).use { scenario ->
                val shown =
                    try {
                        eventually(30.seconds) {
                            withClue({ "화면에 보인 것: ${describe(automation.rootInActiveWindow)}" }) { shownPhoto().shouldNotBeNull() }
                        }
                    } catch (e: AssertionError) {
                        throw AssertionError(readAgain(), e)
                    }
                generateSequence(shown) { it.parent }.first { it.isClickable }.performAction(AccessibilityNodeInfo.ACTION_CLICK) shouldBe
                    true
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
