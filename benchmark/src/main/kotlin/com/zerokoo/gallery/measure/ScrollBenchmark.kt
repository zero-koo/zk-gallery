@file:OptIn(ExperimentalMetricApi::class, ExperimentalPerfettoCaptureApi::class, ExperimentalBenchmarkConfigApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.ExperimentalBenchmarkConfigApi
import androidx.benchmark.ExperimentalConfig
import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.benchmark.perfetto.ExperimentalPerfettoCaptureApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.Direction
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** G2, G3, G4 와 유리의 값. */
@RunWith(AndroidJUnit4::class)
class ScrollBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    /** 되풀이할 때마다 이어서 내려가므로 늘 처음 보는 사진이다. 미리보기를 모두 지우고 시작한다. */
    @Test
    fun gridNeverSeen() = scroll(first = { startOver() }) { repeat(FLINGS) { fling(Direction.DOWN) } }

    /** 뒤에서 찍은 곳을 읽는 동안의 [gridNeverSeen]. 되풀이마다 처음부터 다시 읽는다. */
    @Test
    fun gridWhileReadingPlaces() =
        scroll(
            first = { startOver() },
            each = {
                readPlacesAgain()
                openGallery()
            },
        ) { repeat(FLINGS) { fling(Direction.DOWN) } }

    /** 미리보기를 이미 만들어 둔 곳을 다시 본다. */
    @Test
    fun gridSeenBefore() =
        scroll(
            first = {
                startOver()
                repeat(FLINGS) { fling(Direction.DOWN) }
            },
            each = {
                openTab("photos")
                Thread.sleep(1_500)
            },
        ) { repeat(FLINGS) { fling(Direction.DOWN) } }

    @Test
    fun calendarNeverSeen() =
        scroll(first = {
            startOver()
            openTab("calendar")
            Thread.sleep(2_000)
        }) {
            // 10년치 달력은 마흔여덟 번쯤 튕기면 끝난다. 끝에 닿은 뒤의 되풀이는 빈 화면을 잰다.
            repeat(FLINGS / 2) { fling(Direction.DOWN) }
        }

    @Test
    fun viewer() =
        scroll(first = {
            startOver()
            openViewer()
        }) { repeat(FLINGS) { fling(Direction.RIGHT) } }

    /** 격자의 사진을 눌러 크게 열고 뒤로 닫는다. */
    @Test
    fun viewerOpenAndClose() =
        scroll(first = { startOver() }) {
            repeat(FLINGS / 2) {
                openViewer()
                checkGalleryInFront()
                device.pressBack()
                Thread.sleep(1_500)
            }
        }

    /** 격자 위에 유리 다섯을 띄운다. [gridWithoutGlass] 와 번갈아 잰다. */
    @Test
    fun gridWithGlass() = scroll(first = { startOver { openGlassTuning(glass = true) } }) { repeat(FLINGS) { fling(Direction.DOWN) } }

    @Test
    fun gridWithoutGlass() = scroll(first = { startOver { openGlassTuning(glass = false) } }) { repeat(FLINGS) { fling(Direction.DOWN) } }

    /** `RssFile` 은 바뀔 때만 추적에 적힌다. 넣으면 바뀌지 않은 되풀이는 가장 긴 프레임 같은 다른 수치까지 함께 빠진다. */
    private val memory = listOf(MemoryUsageMetric.SubMetric.HeapSize, MemoryUsageMetric.SubMetric.RssAnon)

    private fun scroll(
        first: MacrobenchmarkScope.() -> Unit,
        each: MacrobenchmarkScope.() -> Unit = {},
        block: MacrobenchmarkScope.() -> Unit,
    ) {
        var ready = false
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(WholeTrace, FrameTimingMetric(), LongestFrame, MemoryUsageMetric(MemoryUsageMetric.Mode.Max, memory)),
            iterations = 10,
            experimentalConfig = ExperimentalConfig(perfettoConfig = ScrollTrace),
            setupBlock = {
                if (!ready) first()
                ready = true
                each()
            },
            measureBlock = block,
        )
    }

    private fun MacrobenchmarkScope.startOver(open: MacrobenchmarkScope.() -> Unit = { openGallery() }) {
        forgetEverything()
        open()
        waitForFirstIndex()
    }
}
