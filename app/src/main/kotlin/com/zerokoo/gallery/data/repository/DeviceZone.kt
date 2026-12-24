package com.zerokoo.gallery.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.ZoneId

/** 기기의 시간대. 보는 동안 바뀌면 새 시간대를 보낸다. */
internal fun deviceZoneFlow(context: Context): Flow<ZoneId> = callbackFlow {
    val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            trySend(ZoneId.systemDefault())
        }
    }
    ContextCompat.registerReceiver(
        context, receiver, IntentFilter(Intent.ACTION_TIMEZONE_CHANGED), ContextCompat.RECEIVER_NOT_EXPORTED,
    )
    // 듣기 시작한 뒤에 읽어야 그 사이에 바뀐 것을 놓치지 않는다.
    send(ZoneId.systemDefault())
    awaitClose { context.unregisterReceiver(receiver) }
}.conflate().distinctUntilChanged()
