package com.zerokoo.gallery.feature.viewer

import android.Manifest
import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.os.Build
import android.provider.MediaStore
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.R
import com.zerokoo.gallery.support.OtherAppPhoto
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldNotBe
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.time.Duration.Companion.seconds

/** 카메라처럼 기기의 사진을 넘긴다. */
@RunWith(AndroidJUnit4::class)
class OpenDevicePhotoTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
    private val photos = List(2) { OtherAppPhoto.create() }

    /** 되돌릴 수 없어 권한 없는 때를 보는 테스트보다 뒤에 돌아야 한다. [FoldTest] 와 같다. */
    @Before fun allowPhotos() =
        automation.grantRuntimePermission(
            context.packageName,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_IMAGES
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            },
        )

    @After fun cleanup() {
        shell("wm size reset")
        shell("input keyevent HOME")
        photos.forEach { it.delete() }
    }

    private fun find(
        name: String,
        node: AccessibilityNodeInfo? = automation.rootInActiveWindow,
    ): AccessibilityNodeInfo? =
        if (node == null || "${node.contentDescription}" == name) {
            node
        } else {
            (0 until node.childCount).firstNotNullOfOrNull { find(name, node.getChild(it)) }
        }

    private suspend fun waitForEveryAction() {
        for (name in listOf(R.string.filmstrip, R.string.add_to_album, R.string.move_to_trash, R.string.info)) {
            eventually(20.seconds) { withClue(context.getString(name)) { find(context.getString(name)).shouldNotBeNull() } }
        }
    }

    /** 색인이 아직 모르는 사진이다. */
    @Test fun a_photo_just_taken_opens_among_the_others_and_stays_when_folded() =
        runBlocking<Unit> {
            shell(
                "am start --activity-clear-task -a ${MediaStore.ACTION_REVIEW} -t image/png " +
                    "-d ${OtherAppPhoto.IMAGES}/${photos.last().id} -n ${context.packageName}/.app.OpenPhotoActivity",
            )
            waitForEveryAction()
            shell("wm size 1848x1848")
            waitForEveryAction()
            automation.performGlobalAction(GLOBAL_ACTION_BACK)
            eventually(20.seconds) { automation.rootInActiveWindow?.packageName shouldNotBe context.packageName }
        }
}
