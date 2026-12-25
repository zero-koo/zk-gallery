@file:OptIn(ExperimentalPerfettoCaptureApi::class)

package com.zerokoo.gallery.measure

import androidx.benchmark.perfetto.ExperimentalPerfettoCaptureApi
import androidx.benchmark.perfetto.PerfettoConfig

/**
 * 넘기는 화면을 잴 때 담는 것. 프레임과 메모리를 셈하는 데 쓰는 것만 담는다.
 * Macrobenchmark 의 기본값은 `gfx` 도 담는데, 에뮬레이터의 GL 드라이버가 거기에 GL 호출마다 구간을 적는다.
 * 그리는 것이 많은 달력에서는 9초에 154MB 가 쓰여 32MB 버퍼가 넘치고, 구간의 끝이 덮여 프레임 여럿이 하나로 보이거나 추적이 끊겨 보인다.
 */
val ScrollTrace =
    PerfettoConfig.Text(
        """
        buffers { size_kb: 65536 fill_policy: RING_BUFFER }
        buffers { size_kb: 4096 fill_policy: RING_BUFFER }
        data_sources { config { name: "linux.ftrace" target_buffer: 0 ftrace_config {
          ftrace_events: "task/task_newtask"
          ftrace_events: "task/task_rename"
          ftrace_events: "kmem/rss_stat"
          atrace_categories: "am"
          atrace_categories: "dalvik"
          atrace_categories: "input"
          atrace_categories: "sched"
          atrace_categories: "view"
          atrace_categories: "wm"
          atrace_apps: "$GALLERY"
          atrace_apps: "com.zerokoo.gallery.measure"
          compact_sched { enabled: true }
        } } }
        data_sources { config { name: "linux.process_stats" target_buffer: 1 process_stats_config {
          scan_all_processes_on_start: true
        } } }
        data_sources { config { name: "android.packages_list" target_buffer: 1 } }
        data_sources { config { name: "android.surfaceflinger.frametimeline" target_buffer: 1 } }
        write_into_file: true
        file_write_period_ms: 1000
        flush_period_ms: 5000
        """.trimIndent(),
    )
