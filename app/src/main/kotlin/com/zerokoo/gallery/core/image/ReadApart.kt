package com.zerokoo.gallery.core.image

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.produceIn

/**
 * 부른 쪽과 떨어져서 읽는다. 사진을 읽는 함수는 도중에 멈출 수 없어, 부른 쪽에 딸려 있으면
 * 화면이 닫힌 뒤에도 다 읽을 때까지 액티비티를 붙잡는다. 부른 쪽이 그만두면 읽은 것은 버린다.
 */
internal suspend fun <T> readApart(
    dispatcher: CoroutineDispatcher,
    read: suspend () -> T,
): T {
    val apart = CoroutineScope(dispatcher)
    try {
        return apart.async { read() }.await()
    } finally {
        apart.cancel()
    }
}

/** 여러 번 읽는 것을 부른 쪽과 떨어져서 읽는다. 그만둔 뒤에 던진 예외는 앱을 끝내니 읽지 못한 것은 [this] 안에서 처리한다. */
internal fun <T> Flow<T>.readApart(dispatcher: CoroutineDispatcher): Flow<T> =
    flow {
        emitAll(this@readApart.produceIn(CoroutineScope(dispatcher)))
    }
