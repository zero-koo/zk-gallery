package com.zerokoo.gallery.app

import android.content.ContentUris
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.await
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.support.MediaStoreTestHelper
import io.kotest.matchers.collections.shouldContain
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** 앱을 실제로 켠다. 켜는 길에서 죽으면 테스트 프로세스도 함께 죽는다. */
@RunWith(AndroidJUnit4::class)
class AppStartTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    /** 앱이 만든 사진이라 사진 권한이 없어도 보인다. */
    private val photo = MediaStoreTestHelper.insertTestJpeg()

    @After fun cleanup() {
        MediaStoreTestHelper.delete(photo)
        db.close()
    }

    @Test fun first_index_finishes_after_launch() = runBlocking<Unit> {
        val workManager = WorkManager.getInstance(context)
        // 앞서 켰을 때 끝난 작업을 이번 것으로 보지 않게 지운다.
        workManager.pruneWork().await()

        ActivityScenario.launch(MainActivity::class.java).use {
            withTimeout(30_000L) {
                workManager.getWorkInfosForUniqueWorkFlow(PhotoIndexWorker.UNIQUE_NAME)
                    .first { works -> works.any { it.state == WorkInfo.State.SUCCEEDED } }
            }
            db.photoIndexDao().allIdsForSync() shouldContain ContentUris.parseId(photo)
        }
    }
}
