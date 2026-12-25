@file:OptIn(ExperimentalMetricApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceSectionMetric
import androidx.benchmark.macro.TraceSectionMetric.Mode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** G5, G6, G7. */
@RunWith(AndroidJUnit4::class)
class IndexBenchmark {

    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test
    fun firstIndex() = benchmark.measureRepeated(
        packageName = GALLERY,
        metrics = listOf(TraceSectionMetric("firstIndex", Mode.Sum), SinceLaunch("firstIndex")),
        iterations = 10,
        setupBlock = { pressHome(); killProcess(); forgetEverything() },
    ) {
        openGallery()
        waitForFirstIndex()
        Thread.sleep(500)
    }

    /** 다른 앱이 사진을 100번 더하고 지운다. 그때마다 맞추기를 한 번 한다. */
    @Test
    fun syncAfterChange() {
        var turn = 0
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(Mode.Min, Mode.Average, Mode.Max, Mode.Count).map { TraceSectionMetric("sync", it) } + ShownAfterSync,
            iterations = 10,
            setupBlock = { if (turn == 0) { forgetEverything(); openGallery(); waitForFirstIndex(); Thread.sleep(5_000) } },
        ) {
            repeat(10) {
                PhotoLibrary.change(turn++)
                Thread.sleep(4_000)
            }
        }
    }
}
