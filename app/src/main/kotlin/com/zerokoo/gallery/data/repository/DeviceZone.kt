package com.zerokoo.gallery.data.repository

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.ZoneId

/** 기기의 시간대. 보는 동안 바뀌면 새 시간대를 보낸다. */
internal fun deviceZoneFlow(context: Context): Flow<ZoneId> =
    context.broadcasts(Intent.ACTION_TIMEZONE_CHANGED).map { ZoneId.systemDefault() }.distinctUntilChanged()

/** 처음에 한 번, 그리고 자정이 지나거나 시계를 고칠 때마다 보낸다. */
internal fun dateChangeFlow(context: Context): Flow<Unit> = context.broadcasts(Intent.ACTION_DATE_CHANGED, Intent.ACTION_TIME_CHANGED)

/** 기기의 시간대. 날이 바뀔 때도 같은 것을 다시 보내, 받는 쪽이 오늘을 새로 셈하게 한다. */
internal fun deviceZoneEachDay(context: Context): Flow<ZoneId> =
    combine(deviceZoneFlow(context), dateChangeFlow(context)) { zone, _ -> zone }

/** 듣기 시작한 뒤에 한 번 보낸다. 받는 쪽이 그때 읽으면 그 사이에 바뀐 것을 놓치지 않는다. */
private fun Context.broadcasts(vararg actions: String): Flow<Unit> =
    callbackFlow {
        val receiver =
            object : BroadcastReceiver() {
                override fun onReceive(
                    context: Context,
                    intent: Intent,
                ) {
                    trySend(Unit)
                }
            }
        val filter = IntentFilter().apply { actions.forEach(::addAction) }
        ContextCompat.registerReceiver(this@broadcasts, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        send(Unit)
        awaitClose { unregisterReceiver(receiver) }
    }.conflate()
