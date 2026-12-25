package com.zerokoo.gallery.data.indexer

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.room.withTransaction
import com.zerokoo.gallery.core.common.traced
import com.zerokoo.gallery.data.mediastore.PlaceReader
import com.zerokoo.gallery.data.mediastore.PlaceReading
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.UnreadPhoto
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 색인에 있는 사진의 찍은 곳을 읽어 담는다. 사용자가 켠 동안에만 읽는다.
 * 켜져 있지 않으면 담은 곳이 하나도 없다. 그래서 끌 때는 먼저 지우고 나서 껐다고 적는다.
 */
class PlaceIndexer(
    private val reader: PlaceReader,
    private val db: AppDatabase,
    private val dataStore: DataStore<Preferences>,
    private val startReading: () -> Unit,
    private val batchSize: Int = 100,
) {
    private val dao = db.photoPlaceDao()

    /** 끄는 일과 담는 일이 겹치면 끈 뒤에 곳이 남는다. */
    private val mutex = Mutex()

    private val _percent = MutableStateFlow<Int?>(null)

    /** 읽는 동안 0 에서 100. 그 밖에는 null. */
    val percent: StateFlow<Int?> = _percent.asStateFlow()

    val isOn: Flow<Boolean> = dataStore.data.map { it[ON] == true }.distinctUntilChanged()

    fun isPermitted(): Boolean = reader.isPermitted()

    /** 권한이 없으면 켜지 않고 거짓을 준다. */
    suspend fun turnOn(): Boolean {
        mutex.withLock {
            if (!isPermitted()) return false
            dataStore.edit { it[ON] = true }
        }
        startReading()
        return true
    }

    suspend fun turnOff() = mutex.withLock { forget() }

    /** 권한이 꺼졌으면 담은 곳을 지우고 끈다. 권한이 돌아와도 사용자가 다시 켜기 전에는 읽지 않는다. */
    suspend fun forgetIfNotPermitted() = mutex.withLock {
        if (isOn.first() && !isPermitted()) forget()
    }

    /** 색인을 맞춘 뒤에 부른다. 새로 읽을 사진이 있으면 뒤에서 읽기 시작한다. */
    suspend fun catchUp() {
        forgetIfNotPermitted()
        if (isOn.first() && dao.unread().isNotEmpty()) startReading()
    }

    /** 색인을 처음부터 다시 만들 때 부른다. */
    suspend fun readAllAgain() {
        dao.markAllUnread()
        catchUp()
    }

    /** 읽지 않은 사진을 모두 한 번씩 읽는다. 묶음마다 담으므로 도중에 끝나도 다음에 이어서 읽는다. */
    suspend fun readUnread() {
        val failed = HashSet<Pair<Long, Long>>()
        try {
            while (true) {
                forgetIfNotPermitted()
                if (!isOn.first()) return
                // 읽는 사이에 색인이 바뀌었을 수 있으니 다 읽으면 다시 묻는다.
                val unread = dao.unread().filter { it.version !in failed }
                if (unread.isEmpty()) return
                unread.chunked(batchSize).forEachIndexed { done, photos ->
                    _percent.value = done * batchSize * 100 / unread.size
                    val rows = traced("readPlaces") { readBatch(photos) } ?: return forgetIfNotPermitted()
                    if (!save(rows)) return
                    rows.filter { it.failedReads > 0 }.mapTo(failed) { it.mediaStoreId to it.dateModified }
                }
            }
        } finally {
            _percent.value = null
        }
    }

    /** 권한이 없으면 null. */
    private suspend fun readBatch(photos: List<UnreadPhoto>): List<PhotoPlaceEntity>? {
        return photos.map { read(it) ?: return null }
    }

    private suspend fun read(photo: UnreadPhoto): PhotoPlaceEntity? = when (val reading = reader.read(photo.mediaStoreId)) {
        is PlaceReading.Found ->
            PhotoPlaceEntity(photo.mediaStoreId, photo.dateModified, reading.place.latitude, reading.place.longitude, failedReads = 0)
        PlaceReading.NoPlace -> PhotoPlaceEntity(photo.mediaStoreId, photo.dateModified, null, null, failedReads = 0)
        PlaceReading.Unreadable -> PhotoPlaceEntity(photo.mediaStoreId, photo.dateModified, null, null, photo.failedReads + 1)
        PlaceReading.NotPermitted -> null
    }

    /** 읽는 사이에 꺼졌으면 담지 않고 거짓을 준다. 색인에서 빠졌거나 바뀐 사진도 담지 않는다. */
    private suspend fun save(rows: List<PhotoPlaceEntity>): Boolean = mutex.withLock {
        if (!isOn.first()) return false
        db.withTransaction {
            val indexed = dao.indexed(rows.map { it.mediaStoreId }).mapTo(HashSet()) { it.version }
            dao.upsertAll(rows.filter { it.mediaStoreId to it.dateModified in indexed })
        }
        true
    }

    private suspend fun forget() {
        dao.deleteAll()
        // 지운 줄이 WAL 파일에 남지 않게 한다.
        withContext(Dispatchers.IO) { db.query("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() } }
        dataStore.edit { it.remove(ON) }
    }

    private val UnreadPhoto.version get() = mediaStoreId to dateModified

    private companion object {
        val ON = booleanPreferencesKey("places_on")
    }
}
