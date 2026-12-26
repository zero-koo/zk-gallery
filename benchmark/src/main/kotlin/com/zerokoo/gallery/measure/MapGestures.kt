package com.zerokoo.gallery.measure

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiObject2
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

private const val ROUNDS = 10
private const val PINCH_PIXELS_PER_SECOND = 800
private const val PINCH = 0.6f

/** UiAutomator 는 오므린 뒤 손을 떼기 전에 이만큼 멈춰 있다. 그동안 새 그림이 없는 것은 끊긴 것이 아니다. */
private const val HOLD_AFTER_CLOSE_NS = 250_000_000L

/**
 * 지도를 키우고 줄이고 민다. 프레임은 세지 않고 손짓마다의 시작과 끝만 적는다. 지도는 앱의 창 안에 `TextureView` 로 그려지므로
 * measure.sh 가 그 창이 화면에 나온 때를 SurfaceFlinger 에서 모아 이 때와 견준다.
 * 지도 탭 말고는 아무것도 누르지 않는다.
 */
@RunWith(AndroidJUnit4::class)
class MapGestures {
    /** 지도 탭을 열고 볼 수 있는지 말한다. 찍은 곳을 켜지 않은 앱에서는 켜지 않고 멈춘다. */
    @Test
    fun open() {
        openTab("map")
        Thread.sleep(12_000)
        checkGalleryInFront()
        for (name in listOf("place_start", "map_without_key", "map_without_play_services", "map_not_loaded", "no_places")) {
            check(!device.hasObject(By.text(text(name)).pkg(GALLERY))) { "지도를 볼 수 없다: $name" }
        }
    }

    @Test
    fun zoom() =
        eachRound {
            val map = map()
            repeat(3) { gesture { map.pinchOpen(PINCH, PINCH_PIXELS_PER_SECOND) } }
            repeat(3) { gesture(HOLD_AFTER_CLOSE_NS) { map.pinchClose(PINCH, PINCH_PIXELS_PER_SECOND) } }
        }

    @Test
    fun pan() =
        eachRound {
            val (x, y) = device.displayWidth / 2 to device.displayHeight / 2
            val (dx, dy) = device.displayWidth / 4 to device.displayHeight / 8
            for ((toX, toY) in listOf(dx to 0, -dx to 0, 0 to dy, 0 to -dy, dx to dy, -dx to -dy, dx to -dy, -dx to dy)) {
                gesture { device.swipe(x - toX, y - toY, x + toX, y + toY, FLING_STEPS) }
            }
        }

    private val times = StringBuilder("round,startNs,movedNs\n")
    private var round = 0

    private fun eachRound(block: () -> Unit) {
        repeat(ROUNDS) { turn ->
            round = turn
            block()
        }
        @Suppress("DEPRECATION") // measure.sh 의 OUT 이 이 폴더다.
        val folder =
            InstrumentationRegistry
                .getInstrumentation()
                .context.externalMediaDirs
                .first()
        File(folder, "gestures.csv").writeText(times.toString())
    }

    /** 손가락이 움직인 때를 적는다. 다음 손짓은 미끄러지던 지도가 멎은 뒤에 한다. */
    private fun gesture(
        holdNs: Long = 0,
        move: () -> Unit,
    ) {
        checkGalleryInFront()
        val start = System.nanoTime()
        move()
        val moved = System.nanoTime() - holdNs
        times.append("$round,$start,$moved\n")
        Thread.sleep(1_000)
    }

    /** 메뉴와 이름표를 피한 가운데에서만 벌리고 오므린다. */
    private fun map(): UiObject2 =
        checkNotNull(device.findObject(By.pkg(GALLERY).depth(0))) { "지도가 없다" }.apply {
            val margins = Rect(device.displayWidth / 5, device.displayHeight / 4, device.displayWidth / 5, device.displayHeight / 4)
            setGestureMargins(margins.left, margins.top, margins.right, margins.bottom)
        }
}
