package com.zerokoo.gallery.support

import android.app.UiAutomation
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.annotation.StringRes
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.OtherAppPhoto.Companion.shell
import io.kotest.assertions.nondeterministic.eventually
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.time.Duration.Companion.seconds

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
 * 홈 키는 늦게 듣는다. 기다리지 않으면 그 뒤에 연 화면을 덮는다.
 * API 30 은 런처가 앞에 있어도 접근성 트리를 주지 않을 때가 있어, 초점이 어디 있는지 창 관리자에게 묻는다.
 */
suspend fun goHome() {
    shell("input keyevent HOME")
    eventually(20.seconds) {
        val focus = shell("dumpsys window").lines().filter { "mCurrentFocus=Window{" in it }
        withClue(focus) { focus.any() && focus.none { "com.zerokoo.gallery" in it } shouldBe true }
    }
}

private fun string(
    @StringRes text: Int,
) = InstrumentationRegistry.getInstrumentation().targetContext.getString(text)
