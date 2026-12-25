package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import kotlinx.coroutines.flow.Flow

interface GridSettingsRepository {
    val densities: Flow<Densities>

    /** [densities] 는 저장을 기다리지 않고 바로 바뀐다. 저장하지 못해도 앱이 떠 있는 동안은 고른 것이 남는다. */
    suspend fun setDensity(
        width: ScreenWidth,
        density: Density,
    )
}
