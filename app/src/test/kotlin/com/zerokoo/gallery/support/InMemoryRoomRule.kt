package com.zerokoo.gallery.support

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.data.room.AppDatabase
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * 읽던 것이 끝난 뒤에 데이터베이스를 닫는다. 화면이 닫혀 코루틴을 취소해도 이미 시작한 읽기는 작업 스레드에서 이어진다.
 * 그사이에 닫으면 읽기가 던진 예외를 다음 테스트가 받는다.
 */
class InMemoryRoomRule : TestWatcher() {
    lateinit var db: AppDatabase
        private set

    private val queryThreads = Executors.newFixedThreadPool(4)

    override fun starting(description: Description) {
        val context: Context = ApplicationProvider.getApplicationContext()
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .setQueryExecutor(queryThreads)
                .build()
    }

    override fun finished(description: Description) {
        queryThreads.shutdown()
        check(queryThreads.awaitTermination(10L, TimeUnit.SECONDS)) { "테스트가 끝났는데 데이터베이스를 아직 쓰고 있다." }
        db.close()
    }
}
