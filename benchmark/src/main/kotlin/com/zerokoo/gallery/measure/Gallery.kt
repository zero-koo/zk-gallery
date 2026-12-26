package com.zerokoo.gallery.measure

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import java.util.regex.Pattern

const val GALLERY = "com.zerokoo.gallery.benchmark"

private val instrumentation get() = InstrumentationRegistry.getInstrumentation()
val device: UiDevice get() = UiDevice.getInstance(instrumentation)

/** 앱이 보여 주는 글. 기기의 언어를 따라간다. */
fun text(name: String): String {
    val gallery = instrumentation.context.createPackageContext(GALLERY, Context.CONTEXT_RESTRICTED).resources

    @Suppress("DiscouragedApi") // 다른 앱의 자원이라 R 이 없다.
    val id =
        gallery.getIdentifier(name, "string", "com.zerokoo.gallery").takeIf { it != 0 } ?: gallery.getIdentifier(name, "string", GALLERY)
    check(id != 0) { "앱에 $name 이라는 글이 없다" }
    return gallery.getText(id).toString()
}

/** 전화가 오거나 다른 앱이 앞에 오면 손짓이 거기에 닿기 전에 멈춘다. 실제 기기에는 쓰던 앱이 있다. */
fun checkGalleryInFront() {
    // 시험을 막 시작했을 때는 앞의 창을 아직 모른다.
    val front =
        generateSequence { instrumentation.uiAutomation.rootInActiveWindow?.packageName ?: "".also { Thread.sleep(100) } }
            .take(30)
            .firstOrNull(CharSequence::isNotEmpty)
    check(front == GALLERY) { "잴 앱이 앞에 없다" }
}

/** 잴 앱의 것만 찾는다. */
fun find(
    what: BySelector,
    timeoutMillis: Long = 10_000,
): UiObject2 = checkNotNull(device.wait(Until.findObject(By.copy(what).pkg(GALLERY)), timeoutMillis)) { "화면에 없다: $what" }

fun press(what: BySelector) {
    val target = find(what)
    checkGalleryInFront()
    target.click()
}

fun grantPhotos() {
    val permission = if (Build.VERSION.SDK_INT >= 33) "READ_MEDIA_IMAGES" else "READ_EXTERNAL_STORAGE"
    device.executeShellCommand("pm grant $GALLERY android.permission.$permission")
}

/** 처음 설치한 것과 같게 한다. */
fun forgetEverything() {
    check("Success" in device.executeShellCommand("pm clear $GALLERY")) { "앱의 자료를 지우지 못했다" }
    grantPhotos()
}

private fun indexing() = By.textStartsWith(text("indexing").substringBefore("%"))

/** 알림줄은 0.5초가 넘어야 나온다. 나오지 않으면 이미 끝난 것이다. */
fun waitForFirstIndex() {
    device.wait(Until.hasObject(indexing()), 3_000)
    check(device.wait(Until.gone(indexing()), 180_000)) { "첫 색인이 3분 안에 끝나지 않았다" }
}

fun MacrobenchmarkScope.openGallery() {
    startActivityAndWait()
    find(By.desc(photo()))
}

fun MacrobenchmarkScope.openGlassTuning(glass: Boolean) {
    startActivityAndWait(Intent().setClassName(GALLERY, "com.zerokoo.gallery.tuning.GlassTuningActivity").putExtra("glass", glass))
    find(By.desc(photo()))
}

/** 찍은 곳을 지우고 처음부터 다시 읽기 시작한다. */
fun readPlacesAgain() {
    device.executeShellCommand("pm grant $GALLERY android.permission.ACCESS_MEDIA_LOCATION")
    device.executeShellCommand("am start -W -n $GALLERY/com.zerokoo.gallery.tuning.PlaceCheckActivity")
    val (start, turnOff) = By.text(text("place_start")) to By.text(text("turn_off"))
    find(By.text(Pattern.compile("${Pattern.quote(text("place_start"))}|${Pattern.quote(text("turn_off"))}")))
    if (device.hasObject(By.copy(turnOff).pkg(GALLERY))) press(turnOff)
    press(start)
    find(turnOff)
}

/** 읽기가 끝날 때까지 기다린다. */
fun waitForPlaces() {
    val reading = By.textStartsWith(text("place_check_reading").substringBefore("%"))
    device.wait(Until.hasObject(reading), 5_000)
    check(device.wait(Until.gone(reading), 600_000)) { "찍은 곳을 10분 안에 다 읽지 못했다" }
}

/** 격자의 사진이 읽는 글. */
fun photo(): Pattern =
    Pattern.compile(
        text("photo_taken_on").split("%s").joinToString(".*") { Pattern.quote(it) },
    )

fun openTab(name: String) = press(By.text(text(name)))

fun openViewer() {
    press(By.desc(photo()))
    find(By.desc(text("share")))
    Thread.sleep(1_500)
}

/** 되풀이 한 번에 넘기는 수. */
const val FLINGS = 8

/** 손가락으로 튕기듯 넘기고 멎을 때까지 둔다. */
fun fling(direction: Direction) {
    val (x, y) = device.displayWidth / 2 to device.displayHeight / 2
    val (dx, dy) =
        when (direction) {
            Direction.DOWN -> 0 to -device.displayHeight / 4
            Direction.UP -> 0 to device.displayHeight / 4
            Direction.RIGHT -> -device.displayWidth * 3 / 10 to 0
            Direction.LEFT -> device.displayWidth * 3 / 10 to 0
        }
    checkGalleryInFront()
    device.swipe(x - dx, y - dy, x + dx, y + dy, FLING_STEPS)
    Thread.sleep(800)
}

/** 한 걸음이 5ms 다. */
const val FLING_STEPS = 16
