package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 기기의 모든 사진을 색인에 담은 마지막 세대 번호. 못 본 사진이 있으면 비워서 다음 맞추기가 건너뛰지 않게 한다. */
class GenerationToken(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun last(): Long? = dataStore.data.map { prefs -> prefs[KEY] }.first()

    suspend fun set(value: Long?) {
        dataStore.edit { prefs -> if (value == null) prefs.remove(KEY) else prefs[KEY] = value }
    }

    companion object {
        private val KEY = longPreferencesKey("last_complete_generation")
    }
}
