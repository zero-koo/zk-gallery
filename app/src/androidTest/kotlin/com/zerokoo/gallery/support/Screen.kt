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

private fun string(
    @StringRes text: Int,
) = InstrumentationRegistry.getInstrumentation().targetContext.getString(text)
