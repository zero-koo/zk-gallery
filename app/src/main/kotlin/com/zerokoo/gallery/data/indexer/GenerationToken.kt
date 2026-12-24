package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** 마지막으로 색인에 담은 사진들의 판. 비어 있으면 다음 맞추기는 건너뛰지 않는다. */
class GenerationToken(
    private val dataStore: DataStore<Preferences>,
) {
    suspend fun last(): String? = dataStore.data.map { prefs -> prefs[KEY] }.first()

    suspend fun set(value: String?) {
        dataStore.edit { prefs -> if (value == null) prefs.remove(KEY) else prefs[KEY] = value }
    }

    companion object {
        /** 색인에 담는 규칙을 바꾸면 번호를 올린다. 그래야 사진이 그대로여도 예전 규칙으로 담은 줄을 한 번 다시 쓴다. */
        private val KEY = stringPreferencesKey("last_synced_token_v2")
    }
}
