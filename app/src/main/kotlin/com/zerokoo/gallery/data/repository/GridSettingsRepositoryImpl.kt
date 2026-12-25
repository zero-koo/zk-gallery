package com.zerokoo.gallery.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.zerokoo.gallery.core.common.ScreenWidth
import com.zerokoo.gallery.data.model.Densities
import com.zerokoo.gallery.data.model.Density
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import java.io.IOException

class GridSettingsRepositoryImpl(
    private val dataStore: DataStore<Preferences>,
) : GridSettingsRepository {
    /** 앱을 켠 뒤에 고른 것. */
    private val chosen = MutableStateFlow(emptyMap<ScreenWidth, Density>())

    override val densities: Flow<Densities> =
        combine(
            // 읽지 못해도 사진은 보여야 한다.
            dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it },
            chosen,
        ) { saved, chosen ->
            val first = Densities()

            fun of(width: ScreenWidth) = chosen[width] ?: saved.density(width) ?: first[width]
            Densities(narrow = of(ScreenWidth.Narrow), wide = of(ScreenWidth.Wide))
        }.distinctUntilChanged()

    override suspend fun setDensity(
        width: ScreenWidth,
        density: Density,
    ) {
        chosen.update { it + (width to density) }
        try {
            dataStore.edit { it[width.key] = density.columns }
        } catch (_: IOException) {
            // 다음에 켤 때 예전 열 수로 돌아갈 뿐이다.
        }
    }

    private fun Preferences.density(width: ScreenWidth): Density? {
        val columns = this[width.key] ?: this[BOTH]
        return Density.choices(width).firstOrNull { it.columns == columns }
    }

    private companion object {
        /** 너비를 가리지 않고 하나만 기억하던 때에 고른 열 수. 그 너비에서 새로 고르기 전까지 쓴다. */
        val BOTH = intPreferencesKey("grid_columns")

        val ScreenWidth.key
            get() =
                when (this) {
                    ScreenWidth.Narrow -> intPreferencesKey("grid_columns_narrow")
                    ScreenWidth.Wide -> intPreferencesKey("grid_columns_wide")
                }
    }
}
