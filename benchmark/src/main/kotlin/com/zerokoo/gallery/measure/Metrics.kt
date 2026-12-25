@file:OptIn(ExperimentalMetricApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.macro.ExperimentalMetricApi
import androidx.benchmark.macro.TraceMetric
import androidx.benchmark.traceprocessor.TraceProcessor

private const val MILLI = 1_000_000.0

/**
 * 수치를 내지 않고, 추적이 재는 일의 끝까지 이어졌는지만 본다. 끊긴 추적도 남은 데서 값을 내어 멀쩡해 보이므로 모든 측정의 맨 앞에 둔다.
 * measureBlock 은 Macrobenchmark 가 재는 일의 처음부터 끝까지 남기는 구간이고, 끝을 적지 못한 구간의 dur 은 -1 이다.
 */
object WholeTrace : TraceMetric() {
    override fun getMeasurements(
        captureInfo: CaptureInfo,
        traceSession: TraceProcessor.Session,
    ): List<Measurement> {
        check(traceSession.query("SELECT 1 FROM slice WHERE name = 'measureBlock' AND dur >= 0").any()) {
            val seconds =
                traceSession.query("SELECT (end_ts - start_ts) / 1000000000 AS seconds FROM trace_bounds").single().long("seconds")
            "추적이 재는 일이 끝나기 전에 끊겼다. ${seconds}초만 남아 이번 값은 쓸 수 없다. 다시 잰다."
        }
        return emptyList()
    }
}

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
            ).map { row ->
                val took = checkNotNull(row.nullableLong("took")) { "앱을 켠 것이나 $section 구간이 추적에 없다." }
                Measurement("${section}SinceLaunchMs", took / MILLI)
            }.toList()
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
            ).map { row ->
                val wait = checkNotNull(row.nullableLong("wait")) { "맞추기나 그 뒤에 격자를 다시 읽은 것이 추적에 없다." }
                Measurement("gridReadAfterSyncMaxMs", wait / MILLI)
            }.toList()
}
