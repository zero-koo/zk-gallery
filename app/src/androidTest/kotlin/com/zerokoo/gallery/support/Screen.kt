package com.zerokoo.gallery.support

import android.app.Activity
import android.app.UiAutomation
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.StringRes
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** 어느 앱의 것이든 지금 화면에서 이름이나 글이 [text] 인 것. */
fun UiAutomation.find(
    @StringRes text: Int,
): AccessibilityNodeInfo? = find(string(text), rootInActiveWindow)

private fun find(
    name: String,
    node: AccessibilityNodeInfo?,
): AccessibilityNodeInfo? =
    if (node == null || "${node.contentDescription}" == name || "${node.text}" == name) {
        node
    } else {
        (0 until node.childCount).firstNotNullOfOrNull { find(name, node.getChild(it)) }
    }

suspend fun UiAutomation.waitFor(
    @StringRes text: Int,
) = eventually(20.seconds) { withClue(string(text)) { find(text).shouldNotBeNull() } }

/** 바뀐 크기로 다시 그린 [text] 를 기다린다. 크기를 바꾼 바로 뒤에는 옛 창이 남아 있다. */
suspend fun UiAutomation.resizeAndWaitFor(
    side: Int,
    @StringRes text: Int,
) {
    shell("wm size ${side}x$side")
    eventually(20.seconds) {
        find(text).shouldNotBeNull()
        Rect().also { rootInActiveWindow.getBoundsInScreen(it) }.width() shouldBe side
    }
}

/**
 * 홈 키는 누른 뒤 늦게 들려, 그 사이에 연 화면을 덮는다. 여는 명령은 차례대로 처리되므로 홈도 액티비티로 연다.
 * 런처가 트리를 줄 만큼 한가해지고 이 앱의 화면도 멈춰야 다 간 것이다. 안드로이드 11 은 멈추기 전에 다시 연 화면의 트리를 끝내 주지 않을 때가 있다.
 */
suspend fun UiAutomation.goHome() {
    eventually(20.seconds) { notShownYetOnApi30().shouldBeEmpty() }
    shell("am start -a ${Intent.ACTION_MAIN} -c ${Intent.CATEGORY_HOME}")
    val opened = TimeSource.Monotonic.markNow()
    eventually(20.seconds) {
        val front = rootInActiveWindow?.packageName?.toString() ?: focusedWindowOnApi30().takeIf { opened.elapsedNow() > 3.seconds }
        front.shouldNotBeNull() shouldNotContain "com.zerokoo.gallery"
        notStopped().shouldBeEmpty()
    }
}

private fun notStopped(): List<Activity> {
    val found = mutableListOf<Activity>()
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        for (stage in listOf(Stage.STARTED, Stage.RESUMED, Stage.PAUSED)) {
            found += ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(stage)
        }
    }
    return found
}

/** API 30 은 화면의 트리를 그 화면이 뜨기 전에도 준다. 뜨기 전에 홈으로 가면 시스템이 그 화면을 멈추는 것을 잊어 PAUSED 로 남는다. */
private fun notShownYetOnApi30(): List<String> =
    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.R) {
        shell("dumpsys activity activities").lines().filter { "mVisibleRequested=true mVisible=false" in it }
    } else {
        emptyList()
    }

/** API 30 은 런처가 앞에 있어도 끝내 트리를 주지 않을 때가 있다. 잠깐 비었을 때 갈음하면 앱이 멈추기 전에 다음 화면을 연다. 그 뒤의 버전은 초점이 가도 런처가 바쁘면 아직 다 간 것이 아니다. */
private fun focusedWindowOnApi30(): String? =
    if (Build.VERSION.SDK_INT == Build.VERSION_CODES.R) {
        shell("dumpsys window").lines().find { "mCurrentFocus=Window{" in it }
    } else {
        null
    }

private fun string(
    @StringRes text: Int,
) = InstrumentationRegistry.getInstrumentation().targetContext.getString(text)
