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
import com.zerokoo.gallery.data.room.dao.PhotoVersion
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
 * 끌 때는 먼저 끄는 중이라고 적고, 다 지운 뒤에 그 글을 없앤다. 지우다 앱이 죽으면 다음에 이어서 지운다.
 */
class PlaceIndexer(
    private val reader: PlaceReader,
    private val db: AppDatabase,
    private val dataStore: DataStore<Preferences>,
    /** 뒤에서 읽기 시작한다. 참이면 돌고 있거나 기다리는 것을 그만두고 바로 새로 시작한다. */
    private val startReading: (anew: Boolean) -> Unit,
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

    /** 권한이 없으면 켜지 않는다. */
    suspend fun turnOn() {
        mutex.withLock {
            if (!isPermitted()) return
            if (state() == false) forget()
            dataStore.edit { it[ON] = true }
        }
        startReading(true)
    }

    suspend fun turnOff() = mutex.withLock { forget() }

    /** 권한이 꺼졌으면 담은 곳을 지우고 끈다. 끄다가 만 것도 마저 지운다. 그 뒤에는 사용자가 다시 켜야 읽는다. */
    suspend fun forgetIfOff() =
        mutex.withLock {
            val on = state() ?: return@withLock
            if (!on || !isPermitted()) forget()
        }

    /** 색인을 맞춘 뒤에 부른다. 새로 읽을 사진이 있으면 뒤에서 읽기 시작한다. */
    suspend fun catchUp() {
        forgetIfOff()
        if (isOn.first() && dao.unread().isNotEmpty()) startReading(false)
    }

    /** 색인을 처음부터 다시 만들 때 부른다. */
    suspend fun readAllAgain() {
        dao.markAllUnread()
        forgetIfOff()
        if (isOn.first()) startReading(true)
    }

    /** 읽지 않은 사진을 모두 한 번씩 읽는다. 묶음마다 담으므로 도중에 끝나도 다음에 이어서 읽는다. */
    suspend fun readUnread() {
        val failed = HashSet<PhotoVersion>()
        try {
            while (true) {
                forgetIfOff()
                if (!isOn.first()) return
                // 읽는 사이에 색인이 바뀌었을 수 있으니 다 읽으면 다시 묻는다.
                val unread = dao.unread().filter { it.version !in failed }
                if (unread.isEmpty()) return
                unread.chunked(batchSize).forEachIndexed { done, photos ->
                    _percent.value = done * batchSize * 100 / unread.size
                    val rows = traced("readPlaces") { readBatch(photos) } ?: return forgetIfOff()
                    if (!save(rows)) return
                    rows.filter { it.failedReads > 0 }.mapTo(failed) { it.version }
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

    private suspend fun read(photo: UnreadPhoto): PhotoPlaceEntity? {
        val (id, dateModified) = photo.version
        return when (val reading = reader.read(id)) {
            is PlaceReading.Found -> PhotoPlaceEntity(id, dateModified, reading.place.latitude, reading.place.longitude, failedReads = 0)
            PlaceReading.NoPlace -> PhotoPlaceEntity(id, dateModified, null, null, failedReads = 0)
            PlaceReading.Unreadable -> PhotoPlaceEntity(id, dateModified, null, null, photo.failedReads + 1)
            PlaceReading.NotPermitted -> null
        }
    }

    /** 읽는 사이에 꺼졌으면 담지 않고 거짓을 준다. 색인에서 빠졌거나 바뀐 사진도 담지 않는다. */
    private suspend fun save(rows: List<PhotoPlaceEntity>): Boolean =
        mutex.withLock {
            if (!isOn.first()) return false
            db.withTransaction {
                val indexed = dao.indexed(rows.map { it.mediaStoreId }).toSet()
                dao.upsertAll(rows.filter { it.version in indexed })
            }
            true
        }

    /** 켰으면 참, 끄는 중이면 거짓, 꺼져 있으면 null. */
    private suspend fun state(): Boolean? = dataStore.data.first()[ON]

    private suspend fun forget() {
        dataStore.edit { it[ON] = false }
        dao.deleteAll()
        if (withContext(Dispatchers.IO) { emptyWal() }) dataStore.edit { it.remove(ON) }
    }

    /**
     * 지운 줄이 WAL 파일에 남지 않게 한다. 읽는 질의가 오래 붙들고 있으면 비우지 못하고 첫 열에 1 을 준다.
     * 그러면 끄는 중으로 남아 다음에 다시 한다.
     */
    private fun emptyWal(): Boolean = db.query("PRAGMA wal_checkpoint(TRUNCATE)", null).use { it.moveToFirst() && it.getInt(0) == 0 }

    private val PhotoPlaceEntity.version get() = PhotoVersion(mediaStoreId, dateModified)

    private companion object {
        val ON = booleanPreferencesKey("places_on")
    }
}
