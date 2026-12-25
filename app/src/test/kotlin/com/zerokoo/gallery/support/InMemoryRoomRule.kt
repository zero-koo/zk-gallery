package com.zerokoo.gallery.support

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.zerokoo.gallery.data.room.AppDatabase
import org.junit.rules.TestWatcher
import org.junit.runner.Description

class InMemoryRoomRule : TestWatcher() {
    lateinit var db: AppDatabase
        private set

    override fun starting(description: Description) {
        val context: Context = ApplicationProvider.getApplicationContext()
        db =
            Room
                .inMemoryDatabaseBuilder(context, AppDatabase::class.java)
                .allowMainThreadQueries()
                .build()
    }

    override fun finished(description: Description) {
        db.close()
    }
}
