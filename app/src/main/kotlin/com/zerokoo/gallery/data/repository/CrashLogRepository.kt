package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.model.CrashLog
import kotlinx.coroutines.flow.Flow

interface CrashLogRepository {
    val log: Flow<CrashLog>

    /** 끄면 남아 있던 기록도 지운다. */
    suspend fun setEnabled(enabled: Boolean)
}
