package com.zerokoo.gallery.support

import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

class FakeGridSettings : GridSettingsRepository {
    override val densities = MutableStateFlow(Densities())

    override suspend fun setDensity(
        width: ScreenWidth,
        density: Density,
    ) = densities.update { saved ->
        when (width) {
            ScreenWidth.Narrow -> saved.copy(narrow = density)
            ScreenWidth.Wide -> saved.copy(wide = density)
        }
    }
}
