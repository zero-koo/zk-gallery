package com.zerokoo.gallery.data.repository

import kotlinx.coroutines.delay

/** MediaStore 의 프로세스가 도중에 죽으면 답이 없다(null). 다시 뜰 때까지 되풀이한다. */
internal suspend fun <T : Any> untilAnswered(read: suspend () -> T?): T {
    while (true) {
        read()?.let { return it }
        delay(1_000L)
    }
}
