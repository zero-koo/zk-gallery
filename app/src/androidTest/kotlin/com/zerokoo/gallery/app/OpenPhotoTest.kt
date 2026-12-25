package com.zerokoo.gallery.app

import android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.MediaStore
import android.view.accessibility.AccessibilityNodeInfo
import androidx.core.net.toUri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.R
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.longs.shouldBeLessThan
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.time.Duration.Companion.seconds

/** 테스트의 APK 에 있는 다른 앱이 이 앱을 부른다. 앱이 죽으면 테스트의 프로세스도 함께 죽는다. */
@RunWith(AndroidJUnit4::class)
class OpenPhotoTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val automation = instrumentation.uiAutomation

    @After fun leave() {
        shell("wm size reset")
        shell("input keyevent HOME")
    }

    private fun open(
        address: String,
        action: String = Intent.ACTION_VIEW,
        newTask: Boolean = false,
    ) = shell(
        "am start --activity-clear-task -n $CALLER/com.zerokoo.gallery.caller.CallerActivity " +
            "--es action $action --es open $address --ez newTask $newTask",
    )

    private fun find(
        name: String,
        node: AccessibilityNodeInfo? = automation.rootInActiveWindow,
    ): AccessibilityNodeInfo? =
        if (node == null || "${node.contentDescription}" == name || "${node.text}" == name) {
            node
        } else {
            (0 until node.childCount).firstNotNullOfOrNull { find(name, node.getChild(it)) }
        }

    private suspend fun waitFor(text: Int) =
        eventually(20.seconds) { withClue(context.getString(text)) { find(context.getString(text)).shouldNotBeNull() } }

    private suspend fun waitForCaller() = eventually(20.seconds) { automation.rootInActiveWindow?.packageName shouldBe CALLER }

    @Test fun a_lent_photo_opens_alone_and_back_returns_to_the_caller() =
        runBlocking<Unit> {
            for (action in listOf(Intent.ACTION_VIEW, MediaStore.ACTION_REVIEW, "com.android.camera.action.REVIEW")) {
                open("$LENT/photo", action)
                waitFor(R.string.borrowed_photo)
                waitFor(R.string.share)
                for (absent in listOf(R.string.favorites, R.string.add_to_album, R.string.move_to_trash, R.string.filmstrip)) {
                    find(context.getString(absent)).shouldBeNull()
                }
                automation.performGlobalAction(GLOBAL_ACTION_BACK)
                waitForCaller()
            }
        }

    /** 카메라는 새 태스크로 부르기도 한다. 앞서 연 사진이 남아 있어도 뒤로 한 번이면 부른 앱이다. */
    @Test fun one_back_returns_to_the_caller_even_after_an_earlier_photo_was_left_open() =
        runBlocking<Unit> {
            open("$LENT/photo", newTask = true)
            waitFor(R.string.borrowed_photo)
            shell("input keyevent HOME")
            open("$LENT/text", newTask = true)
            waitFor(R.string.borrowed_photo)
            automation.performGlobalAction(GLOBAL_ACTION_BACK)
            waitForCaller()
        }

    /** 접고 펴면 처음부터 다시 읽는다. 그때는 이미 거두어 간 뒤다. */
    @Test fun a_photo_taken_back_while_open_does_not_crash() =
        runBlocking<Unit> {
            open("$LENT/photo")
            waitFor(R.string.borrowed_photo)
            shell("am broadcast -n $CALLER/com.zerokoo.gallery.caller.TakeBackReceiver --es uri $LENT/photo")
            shell("wm size 1848x1848")
            waitFor(R.string.borrowed_photo)
            find(context.getString(R.string.share))!!
                .let { generateSequence(it) { node -> node.parent }.first { node -> node.isClickable } }
                .performAction(AccessibilityNodeInfo.ACTION_CLICK)
            waitFor(R.string.borrowed_not_shared)
        }

    @Test fun what_can_not_be_read_leaves_the_viewer_with_a_way_back() =
        runBlocking<Unit> {
            for (name in listOf("text", "buggy", "endless", "%2F..%2F%7Bphoto%7D%25%23")) {
                withClue(name) {
                    open("$LENT/$name")
                    waitFor(R.string.borrowed_photo)
                    delay(1_000L)
                    automation.performGlobalAction(GLOBAL_ACTION_BACK)
                    waitForCaller()
                }
            }
        }

    /** 9억 화소다. 통째로 풀면 2.7GB 를 쓴다. */
    @Test fun a_picture_made_to_fill_the_memory_is_not_read() =
        runBlocking<Unit> {
            open("$LENT/huge")
            waitFor(R.string.borrowed_photo)
            delay(8_000L)
            val peakKb =
                File("/proc/self/status")
                    .readLines()
                    .first { it.startsWith("VmHWM") }
                    .filter(Char::isDigit)
                    .toLong()
            peakKb shouldBeLessThan 1_000_000L
        }

    /** 다른 앱의 파일을 읽는 동안 그 앱이 죽으면 안드로이드는 읽던 앱까지 죽이기도 한다. */
    @Test fun the_caller_dying_while_its_photo_is_read_does_not_take_this_app_with_it() =
        runBlocking<Unit> {
            open("$LENT/endless")
            waitFor(R.string.borrowed_photo)
            delay(2_000L)
            shell("am force-stop $CALLER")
            delay(2_000L)
        }

    @Test fun addresses_that_are_not_another_apps_photo_are_refused() =
        runBlocking<Unit> {
            val own = context.packageName
            val refused =
                listOf(
                    "content://$own.androidx-startup/x",
                    "content://0@$own.androidx-startup/x",
                    "file:///data/data/$own/databases/gallery.db",
                    "https://example.com/a.png",
                    "$LENT/${"a".repeat(20_000)}",
                )
            for (address in refused) {
                withClue(address.take(60)) {
                    open(address)
                    waitFor(R.string.photo_not_openable)
                    automation.performGlobalAction(GLOBAL_ACTION_BACK)
                    waitForCaller()
                }
            }
            open("$LENT/photo", action = MediaStore.ACTION_REVIEW_SECURE)
            waitFor(R.string.photo_not_openable)
        }

    @Test fun only_content_photos_are_offered_to_this_app() {
        fun offered(
            action: String,
            address: String,
            type: String? = "image/png",
        ) = context.packageManager
            .queryIntentActivities(
                Intent(action).setDataAndType(address.toUri(), type).setPackage(context.packageName),
                PackageManager.MATCH_DEFAULT_ONLY,
            ).isNotEmpty()

        offered(Intent.ACTION_VIEW, "$LENT/photo") shouldBe true
        offered(MediaStore.ACTION_REVIEW, "$LENT/photo") shouldBe true
        offered("com.android.camera.action.REVIEW", "$LENT/photo") shouldBe true
        offered(MediaStore.ACTION_REVIEW_SECURE, "$LENT/photo") shouldBe false
        offered(Intent.ACTION_EDIT, "$LENT/photo") shouldBe false
        offered(Intent.ACTION_VIEW, "file:///sdcard/a.png") shouldBe false
        offered(Intent.ACTION_VIEW, "https://example.com/a.png") shouldBe false
        offered(Intent.ACTION_VIEW, "$LENT/photo", "video/mp4") shouldBe false
        offered(Intent.ACTION_PICK, "$LENT/photo") shouldBe false
        offered(Intent.ACTION_GET_CONTENT, "$LENT/photo") shouldBe false
    }

    private companion object {
        const val CALLER = "com.zerokoo.gallery.test"
        const val LENT = "content://com.zerokoo.gallery.caller"
    }
}
