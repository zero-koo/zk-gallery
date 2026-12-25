@file:OptIn(ExperimentalMetricApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.benchmark.macro.MemoryUsageMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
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
            repeat(FLINGS) { fling(Direction.DOWN) }
        }

    @Test
    fun viewer() =
        scroll(first = {
            startOver()
            openViewer()
        }) { repeat(FLINGS) { fling(Direction.RIGHT) } }

    /** 격자 위에 유리 다섯을 띄운다. [gridWithoutGlass] 와 번갈아 잰다. */
    @Test
    fun gridWithGlass() = scroll(first = { startOver { openGlassTuning(glass = true) } }) { repeat(FLINGS) { fling(Direction.DOWN) } }

    @Test
    fun gridWithoutGlass() = scroll(first = { startOver { openGlassTuning(glass = false) } }) { repeat(FLINGS) { fling(Direction.DOWN) } }

    private fun scroll(
        first: MacrobenchmarkScope.() -> Unit,
        each: MacrobenchmarkScope.() -> Unit = {},
        block: MacrobenchmarkScope.() -> Unit,
    ) {
        var ready = false
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(FrameTimingMetric(), MemoryUsageMetric(MemoryUsageMetric.Mode.Max)),
            iterations = 10,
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
