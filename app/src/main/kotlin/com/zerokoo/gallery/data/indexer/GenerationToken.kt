package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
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

    /** 색인을 한 번이라도 끝까지 만들었는지. 판이 비어 있는 것은 다시 맞추라는 뜻일 뿐이라 따로 남긴다. */
    suspend fun hasFirstIndex(): Boolean = dataStore.data.first()[FIRST_INDEX] == true

    suspend fun finishFirstIndex() {
        dataStore.edit { prefs -> prefs[FIRST_INDEX] = true }
    }

    companion object {
        private val FIRST_INDEX = booleanPreferencesKey("first_index_done")


        /** 색인에 담는 규칙을 바꾸면 번호를 올린다. 그래야 사진이 그대로여도 예전 규칙으로 담은 줄을 한 번 다시 쓴다. */
        private val KEY = stringPreferencesKey("last_synced_token_v2")
    }
}
