@file:OptIn(ExperimentalMetricApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.MacrobenchmarkScope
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
    fun firstIndex() =
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(WholeTrace, TraceSectionMetric("firstIndex", Mode.Sum), SinceLaunch("firstIndex")),
            iterations = 10,
            setupBlock = {
                pressHome()
                killProcess()
                forgetEverything()
            },
        ) {
            openGallery()
            waitForFirstIndex()
            Thread.sleep(500)
        }

    /** 다른 앱이 사진을 100번 더하고 지운다. 그때마다 맞추기를 한 번 한다. */
    @Test
    fun syncAfterChange() = syncAfterChange { }

    /** 찍은 곳을 모두 읽어 둔 채로, 새 사진의 것도 읽으면서. */
    @Test
    fun syncWithPlaces() =
        syncAfterChange {
            readPlacesAgain()
            waitForPlaces()
            openGallery()
        }

    /** 모든 사진의 파일에서 찍은 곳을 읽는 데 든 시간. 데이터베이스에 담는 시간은 빠진다. */
    @Test
    fun readPlaces() =
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(WholeTrace, TraceSectionMetric("readPlaces", Mode.Sum), TraceSectionMetric("readPlaces", Mode.Max)),
            iterations = 3,
            setupBlock = {
                forgetEverything()
                openGallery()
                waitForFirstIndex()
            },
        ) {
            readPlacesAgain()
            waitForPlaces()
        }

    private fun syncAfterChange(prepare: MacrobenchmarkScope.() -> Unit) {
        var turn = 0
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics =
                listOf(WholeTrace, ShownAfterSync) +
                    listOf(Mode.Min, Mode.Average, Mode.Max, Mode.Count).map { TraceSectionMetric("sync", it) },
            iterations = 10,
            setupBlock = {
                if (turn == 0) {
                    forgetEverything()
                    openGallery()
                    waitForFirstIndex()
                    Thread.sleep(5_000)
                    prepare()
                }
            },
        ) {
            repeat(10) {
                PhotoLibrary.change(turn++)
                Thread.sleep(4_000)
            }
        }
    }
}
