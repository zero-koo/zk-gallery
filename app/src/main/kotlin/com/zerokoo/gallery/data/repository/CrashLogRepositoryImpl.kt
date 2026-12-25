package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.model.CrashLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext

/** 기록은 앱이 죽을 때만 늘어나므로, 앱이 떠 있는 동안에는 켜고 끌 때만 다시 읽는다. */
class CrashLogRepositoryImpl(
    private val handler: CrashHandler,
) : CrashLogRepository {
    private val changes = MutableStateFlow(0)

    override val log: Flow<CrashLog> = changes.map { CrashLog(handler.enabled, handler.read()) }.flowOn(Dispatchers.IO)

    override suspend fun setEnabled(enabled: Boolean) {
        withContext(Dispatchers.IO) { handler.enabled = enabled }
        changes.update { it + 1 }
    }
}
