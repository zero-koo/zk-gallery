package com.zerokoo.gallery.data.indexer

import android.os.Looper
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.coroutineScope
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.zerokoo.gallery.support.FakeMediaStorePhotoSource
import com.zerokoo.gallery.support.FakePlaceReader
import com.zerokoo.gallery.support.InMemoryRoomRule
import com.zerokoo.gallery.support.TestPhotoFactory.photo
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class MediaStoreContentObserverTest {
    @get:Rule val rule = InMemoryRoomRule()

    private val source = FakeMediaStorePhotoSource()
    private val tokenFile =
        java.io.File
            .createTempFile("gen", ".preferences_pb")
            .apply { deleteOnExit() }
    private val dataStore = PreferenceDataStoreFactory.create(scope = TestScope(UnconfinedTestDispatcher())) { tokenFile }
    private val token = GenerationToken(dataStore)
    private val indexer by lazy {
        PhotoIndexer(
            source,
            db = rule.db,
            photoIndexDao = rule.db.photoIndexDao(),
            favoriteDao = rule.db.favoriteDao(),
            albumDao = rule.db.albumDao(),
            generationToken = token,
        )
    }
    private val reader = FakePlaceReader()
    private var readingStarts = 0
    private val places by lazy { PlaceIndexer(reader, rule.db, dataStore, startReading = { readingStarts++ }) }
    private val process =
        object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry(this)
        }

    @Test fun `권한 창이 닫혀 앱이 다시 앞으로 오면 새로 허용한 사진을 맞춘다`() {
        source.setPhotos(listOf(photo(1L), photo(2L)))
        source.allowOnly(1L)
        process.lifecycle.addObserver(
            MediaStoreContentObserver(ApplicationProvider.getApplicationContext(), indexer, places, debounceMillis = 0L),
        )
        process.lifecycle.currentState = Lifecycle.State.RESUMED
        awaitIndex(setOf(1L))

        process.lifecycle.currentState = Lifecycle.State.STARTED
        source.allowAll()
        process.lifecycle.currentState = Lifecycle.State.RESUMED
        awaitIndex(setOf(1L, 2L))
    }

    @Test fun `앞으로 오면 새 사진의 찍은 곳을 읽기 시작하고, 권한이 꺼졌으면 지운다`() {
        source.setPhotos(listOf(photo(1L)))
        reader.place(1L, 10.0, 20.0)
        runBlocking { places.turnOn() }
        readingStarts = 0
        process.lifecycle.addObserver(
            MediaStoreContentObserver(ApplicationProvider.getApplicationContext(), indexer, places, debounceMillis = 0L),
        )
        process.lifecycle.currentState = Lifecycle.State.RESUMED
        await { readingStarts == 1 }
        runBlocking { places.readUnread() }

        process.lifecycle.currentState = Lifecycle.State.STARTED
        reader.permitted = false
        process.lifecycle.currentState = Lifecycle.State.RESUMED
        await { runBlocking { !places.isOn.first() } }
        runBlocking {
            rule.db
                .photoPlaceDao()
                .unread()
                .map { it.version.mediaStoreId }
        } shouldBe listOf(1L)
    }

    /** 찍은 곳을 지우는 일은 데이터베이스를 규칙이 모르는 스레드에서 바로 읽는다. 닫기 전에 끝나게 한다. */
    @After fun finishSyncing() =
        await {
            process.lifecycle.coroutineScope.coroutineContext.job.children
                .none()
        }

    private fun await(condition: () -> Boolean) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (!condition()) {
            check(System.nanoTime() < deadline) { "5초 안에 되지 않았다" }
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10L)
        }
    }

    private fun awaitIndex(expected: Set<Long>) {
        val deadline = System.nanoTime() + 5_000_000_000L
        while (indexedIds() != expected && System.nanoTime() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10L)
        }
        indexedIds() shouldBe expected
    }

    private fun indexedIds() =
        runBlocking {
            rule.db
                .photoIndexDao()
                .allIdsForSync()
                .toSet()
        }
}
