package com.zerokoo.gallery.data.indexer

import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.booleans.shouldBeTrue
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(AndroidJUnit4::class)
class MediaStoreContentObserverTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val inserted = mutableListOf<android.net.Uri>()

    @After fun cleanup() {
        inserted.forEach(MediaStoreTestHelper::delete)
    }

    @Test
    fun raw_ContentObserver_fires_on_MediaStore_insert() {
        runBlocking {
            val fired = AtomicBoolean(false)
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        fired.set(true)
                    }
                }
            context.contentResolver.registerContentObserver(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                // notifyForDescendants =
                true,
                observer,
            )
            try {
                inserted.add(MediaStoreTestHelper.insertTestJpeg())

                withTimeout(3000L) {
                    while (!fired.get()) delay(50L)
                }
                fired.get().shouldBeTrue()
            } finally {
                context.contentResolver.unregisterContentObserver(observer)
            }
        }
    }
}
