package com.zerokoo.gallery.core.common

import android.os.Trace
import java.util.concurrent.atomic.AtomicInteger

private val cookies = AtomicInteger()

/** [block] 이 걸린 시간을 시스템 추적에 [name] 으로 남긴다. `benchmark` 모듈이 이 이름으로 찾는다. */
suspend fun <T> traced(
    name: String,
    block: suspend () -> T,
): T {
    val cookie = cookies.incrementAndGet()
    Trace.beginAsyncSection(name, cookie)
    try {
        return block()
    } finally {
        Trace.endAsyncSection(name, cookie)
    }
}
