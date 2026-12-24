package com.zerokoo.gallery.data.repository

import android.content.Context
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import java.time.ZoneId

internal fun deviceZoneFlow(context: Context): Flow<ZoneId> = flowOf(ZoneId.systemDefault())
