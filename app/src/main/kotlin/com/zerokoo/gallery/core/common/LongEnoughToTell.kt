package com.zerokoo.gallery.core.common

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest

private const val QUIET_MILLIS = 500L

/** 사진이 적으면 색인이 금방 끝난다. 그때도 진행률을 보이면 화면이 한 번 덜컥인다. */
@OptIn(ExperimentalCoroutinesApi::class)
fun longEnoughToTell(percent: Flow<Int?>): Flow<Int?> =
    percent
        .map { it != null }
        .distinctUntilChanged()
        .transformLatest { indexing ->
            emit(null)
            if (indexing) {
                delay(QUIET_MILLIS)
                emitAll(percent)
            }
        }.distinctUntilChanged()
