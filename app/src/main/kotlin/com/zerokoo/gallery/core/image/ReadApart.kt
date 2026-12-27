package com.zerokoo.gallery.core.image

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow

/**
 * 부른 쪽과 떨어져서 읽는다. 사진을 읽는 함수는 도중에 멈출 수 없어, 부른 쪽에 딸려 있으면
 * 화면이 닫힌 뒤에도 다 읽을 때까지 액티비티를 붙잡는다. 부른 쪽이 그만두어 받지 못한 것은 [letGo] 가 놓는다.
 */
internal suspend fun <T> readApart(
    dispatcher: CoroutineDispatcher,
    letGo: (T) -> Unit = {},
    read: suspend () -> T,
): T = readManyApart(dispatcher, letGo) { give -> give(read()) }.first()

/** 여러 번 읽는 것을 부른 쪽과 떨어져서 읽는다. */
internal fun <T> readManyApart(
    dispatcher: CoroutineDispatcher,
    letGo: (T) -> Unit,
    read: suspend (give: suspend (T) -> Unit) -> Unit,
): Flow<T> =
    flow {
        // 읽는 쪽에서 그만두었는지 보는 것으로는 모자란다. 보낸 것이 메인 스레드의 차례를 기다리는 사이에도 그만둔다.
        val given = Channel(Channel.BUFFERED, onUndeliveredElement = letGo)
        val reading = CoroutineScope(dispatcher).async { read(given::send) }
        reading.invokeOnCompletion { given.close(it) }
        try {
            emitAll(given)
        } finally {
            reading.cancel()
        }
    }
