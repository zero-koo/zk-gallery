package com.zerokoo.gallery.e2e

import android.graphics.Rect
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.StaleObjectException
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import java.io.ByteArrayOutputStream
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

private val TIMEOUT = 30.seconds
private const val POLL_MILLIS = 100L

/** 기기에 지금 보이는 것. 앱의 것도 시스템의 창도 같은 길로 찾고 누른다. */
object Screen {
    private val device: UiDevice = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())

    fun waitFor(what: BySelector): UiObject2 = waitUntil("$what 이 보인다") { device.findObject(what) }

    fun waitUntilGone(what: BySelector) {
        waitUntil("$what 이 사라진다") { if (device.hasObject(what)) null else Unit }
    }

    /** 움직이는 것을 누르면 손가락이 닿을 때는 다른 것이 그 자리에 있다. 두 번 이어 본 자리가 같으면 누른다. */
    fun tap(what: BySelector) {
        var last: Rect? = null
        val place =
            waitUntil("$what 이 멈춘다") {
                val seen = device.findObject(what)?.takeIf { it.isEnabled }?.visibleBounds
                seen.takeIf { it == last }.also { last = seen }
            }
        device.click(place.centerX(), place.centerY())
    }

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
