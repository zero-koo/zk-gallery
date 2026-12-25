package com.zerokoo.gallery.data.mediastore

import android.database.sqlite.SQLiteDatabase
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NewestFirstTest {
    @Test fun `날짜 모름이 맨 앞이고, 없는 찍은 때는 고친 때로, 앞날은 지금으로 보고 최근 것부터 놓는다`() {
        val now = 10_000_000L
        val idsInOrder =
            SQLiteDatabase.create(null).use { db ->
                db.execSQL("CREATE TABLE images (_id INTEGER, datetaken INTEGER, date_modified INTEGER)")
                db.execSQL(
                    """
                    INSERT INTO images VALUES
                        (1, 8000000, 1),
                        (2, NULL, 9000),
                        (3, 0, 7000),
                        (4, NULL, 0),
                        (5, 0, NULL),
                        (6, ${now * 9}, 1),
                        (7, ${now * 2}, 1),
                        (8, -5000, 9999)
                    """.trimIndent(),
                )
                db.rawQuery("SELECT _id FROM images ORDER BY ${MediaStoreColumns.newestFirst(now)}", null).use { c ->
                    generateSequence { if (c.moveToNext()) c.getInt(0) else null }.toList()
                }
            }
        idsInOrder shouldBe listOf(5, 4, 7, 6, 2, 1, 3, 8)
    }
}
