package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class GenerationToken(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun last(): Long? = dataStore.data.map { prefs -> prefs[KEY] }.first()

    suspend fun set(value: Long) {
        dataStore.edit { prefs -> prefs[KEY] = value }
    }

    companion object {
        private val KEY = longPreferencesKey("last_synced_generation")
    }
}
