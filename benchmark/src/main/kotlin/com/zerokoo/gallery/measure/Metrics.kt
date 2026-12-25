@file:OptIn(ExperimentalMetricApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.traceprocessor.TraceProcessor

private const val MILLI = 1_000_000.0

/** 앱을 누른 때부터 [section] 이 끝날 때까지. */
class SinceLaunch(
    private val section: String,
) : TraceMetric() {
    override fun getMeasurements(
        captureInfo: CaptureInfo,
        traceSession: TraceProcessor.Session,
    ): List<Measurement> =
        traceSession
            .query(
                """
                SELECT (SELECT max(ts + dur) FROM slice WHERE name = '$section') - min(ts) AS took
                FROM slice WHERE name LIKE 'launching: $GALLERY%'
                """.trimIndent(),
            ).map { Measurement("${section}SinceLaunchMs", it.long("took") / MILLI) }
            .toList()
}

/** 맞추기가 끝난 뒤 격자가 새 목록을 다 읽을 때까지. 그 뒤로는 한 프레임을 그리는 일만 남는다. */
object ShownAfterSync : TraceMetric() {
    override fun getMeasurements(
        captureInfo: CaptureInfo,
        traceSession: TraceProcessor.Session,
    ): List<Measurement> =
        traceSession
            .query(
                """
                SELECT max(wait) AS wait FROM (
                    SELECT max(grid.ts + grid.dur) - (sync.ts + sync.dur) AS wait
                    FROM slice sync JOIN slice grid
                      ON grid.name = 'readPhotos' AND grid.ts BETWEEN sync.ts + 1 AND sync.ts + sync.dur + 1000000000
                    WHERE sync.name = 'sync' GROUP BY sync.id
                )
                """.trimIndent(),
            ).map { Measurement("gridReadAfterSyncMaxMs", it.long("wait") / MILLI) }
            .toList()
}
