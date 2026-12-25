package com.zerokoo.gallery.measure

import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** G1. timeToInitialDisplay 는 첫 프레임, timeToFullDisplay 는 격자가 놓일 때까지다. */
@RunWith(AndroidJUnit4::class)
class StartBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test
    fun coldStart() =
        benchmark.measureRepeated(
            packageName = GALLERY,
            metrics = listOf(WholeTrace, StartupTimingMetric()),
            startupMode = StartupMode.COLD,
            iterations = 10,
            setupBlock = {
                grantPhotos()
                pressHome()
            },
        ) { openGallery() }
}
