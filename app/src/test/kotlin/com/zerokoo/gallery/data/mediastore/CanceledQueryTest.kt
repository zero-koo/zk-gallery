package com.zerokoo.gallery.data.mediastore

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class CanceledQueryTest {
    private val media = Robolectric.buildContentProvider(SlowPhotos::class.java).create(MediaStore.AUTHORITY).get()
    private val source = AndroidMediaStorePhotoSource(ApplicationProvider.getApplicationContext())

    @Test fun `버려진 읽기는 MediaStore 의 질의를 멈춘다`() =
        runBlocking<Unit> {
            val load = launch(Dispatchers.Default) { source.queryTrashed() }
            media.started.await(5, TimeUnit.SECONDS) shouldBe true

            withTimeout(5_000L) { load.cancelAndJoin() }

            media.canceled shouldBe true
        }

    /** 3초 동안 답하지 않는 MediaStore. */
    class SlowPhotos : ContentProvider() {
        @Volatile var canceled = false
        val started = CountDownLatch(1)

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            args: Bundle?,
            signal: CancellationSignal?,
        ): Cursor? {
            started.countDown()
            repeat(300) {
                if (signal?.isCanceled == true) {
                    canceled = true
                    throw OperationCanceledException()
                }
                Thread.sleep(10L)
            }
            return null
        }

        override fun onCreate() = true

        override fun query(
            uri: Uri,
            projection: Array<String>?,
            selection: String?,
            args: Array<String>?,
            order: String?,
        ): Cursor? = null

        override fun getType(uri: Uri): String? = null

        override fun insert(
            uri: Uri,
            values: ContentValues?,
        ): Uri? = null

        override fun delete(
            uri: Uri,
            selection: String?,
            args: Array<String>?,
        ) = 0

        override fun update(
            uri: Uri,
            values: ContentValues?,
            selection: String?,
            args: Array<String>?,
        ) = 0
    }
}
