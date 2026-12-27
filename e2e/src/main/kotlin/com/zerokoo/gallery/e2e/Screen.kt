package com.zerokoo.gallery.e2e

import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import java.io.ByteArrayOutputStream
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val TIMEOUT = 30.seconds
private const val POLL_MILLIS = 100L

/** 한 걸음이 5ms 다. */
private const val SWIPE_STEPS = 20

/** 화면 끝의 뒤로 가기 손짓이 되지 않게 너비의 이만큼으로 나눈 자리를 양 끝에 비운다. */
private const val SWIPE_MARGIN = 10

/** 기기에 지금 보이는 것. 앱의 것도 시스템의 창도 같은 길로 찾고 누른다. */
object Screen {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device: UiDevice = UiDevice.getInstance(instrumentation)

    fun waitFor(what: BySelector) {
        waitUntil("$what 이 보인다") { device.findObject(what) }
    }

    fun waitUntilGone(what: BySelector) {
        waitUntil("$what 이 사라진다") { if (device.hasObject(what)) null else Unit }
    }

    fun tap(what: BySelector) {
        val place = placeOf(what)
        device.click(place.centerX(), place.centerY())
    }

    fun swipeLeft(what: BySelector) {
        val place = placeOf(what)
        val margin = place.width() / SWIPE_MARGIN
        device.swipe(place.right - margin, place.centerY(), place.left + margin, place.centerY(), SWIPE_STEPS)
    }

    fun type(
        what: BySelector,
        text: String,
    ) {
        waitUntil("$what 에 글을 쓴다") { device.findObject(what)?.also { it.text = text } }
    }

    /** 글 칸에서 엔터를 친다. 키보드가 뜨면 창이 밀려 올라가, 창의 단추는 자리를 잰 뒤에도 움직일 수 있다. */
    fun pressEnter(field: BySelector) {
        waitUntil("$field 이 글을 받는다") { device.findObject(field)?.takeIf { it.isFocused && hasFocus(it.applicationPackage) } }
        device.pressEnter()
    }

    /**
     * 움직이는 것을 누르면 손가락이 닿을 때는 다른 것이 그 자리에 있다. 두 번 이어 본 자리가 같아야 멈춘 것이다.
     * 막 뜬 창은 단추가 보여도 초점을 받기 전에는 누른 것을 버릴 때가 있다.
     */
    private fun placeOf(what: BySelector): Rect {
        var last: Rect? = null
        return waitUntil("$what 이 멈춘다") {
            val seen = device.findObject(what)?.takeIf { it.isEnabled && hasFocus(it.applicationPackage) }?.visibleBounds
            seen.takeIf { it == last }.also { last = seen }
        }
    }

    private fun hasFocus(app: String) = instrumentation.uiAutomation.windows.any { it.isFocused && it.root?.packageName == app }

    private fun <T : Any> waitUntil(
        what: String,
        look: () -> T?,
    ): T {
        val deadline = TimeSource.Monotonic.markNow() + TIMEOUT
        while (!deadline.hasPassedNow()) {
            val seen =
                try {
                    look()
                } catch (_: StaleObjectException) {
                    // 찾은 뒤에 화면이 바뀌었다. 바뀐 화면에서 다시 본다.
                    null
                }
            if (seen != null) return seen
            Thread.sleep(POLL_MILLIS)
        }
        throw AssertionError("$TIMEOUT 안에 되지 않았다: $what. 화면에 있던 것: ${describe()}")
    }

    private fun describe() = ByteArrayOutputStream().also(device::dumpWindowHierarchy).toString(Charsets.UTF_8.name())
}
