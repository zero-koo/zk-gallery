package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.Density
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow

class FakeGridSettings : GridSettingsRepository {
    override val density = MutableStateFlow(Density.Three)
    override suspend fun setDensity(density: Density) { this.density.value = density }
}
