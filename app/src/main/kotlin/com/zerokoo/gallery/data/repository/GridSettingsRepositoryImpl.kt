package com.zerokoo.gallery.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import com.zerokoo.gallery.data.model.Density
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.IOException

class GridSettingsRepositoryImpl(private val dataStore: DataStore<Preferences>) : GridSettingsRepository {

    /** 앱을 켠 뒤에 고른 것. */
    private val chosen = MutableStateFlow<Density?>(null)

    override val density: Flow<Density> = combine(
        // 읽지 못해도 사진은 보여야 한다.
        dataStore.data.catch { if (it is IOException) emit(emptyPreferences()) else throw it },
        chosen,
    ) { saved, chosen -> chosen ?: Density.entries.firstOrNull { it.columns == saved[COLUMNS] } ?: Density.Three }
        .distinctUntilChanged()

    override suspend fun setDensity(density: Density) {
        chosen.value = density
        try {
            dataStore.edit { it[COLUMNS] = density.columns }
        } catch (_: IOException) {
            // 다음에 켤 때 예전 열 수로 돌아갈 뿐이다.
        }
    }

    private companion object {
        val COLUMNS = intPreferencesKey("grid_columns")
    }
}
