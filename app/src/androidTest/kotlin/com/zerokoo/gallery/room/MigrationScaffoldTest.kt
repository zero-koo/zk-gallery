package com.zerokoo.gallery.room

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.model.TagPath
import com.zerokoo.gallery.data.room.AddTags
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity
import io.kotest.matchers.collections.shouldContainExactlyInAnyOrder
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationScaffoldTest {
    @get:Rule
    val helper: MigrationTestHelper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            AppDatabase::class.java,
        )

    @Test
    fun version_1_schema_loads_from_exported_snapshot() {
        helper.createDatabase(TEST_DB, 1).use {
            // Just opening the DB at v1 against the exported schema is sufficient;
            // if the schema JSON drifts from the entity definitions, this fails.
        }
    }

    @Test
    fun version_1_records_survive_the_move_to_the_latest_version() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            db
                .execSQL(
                    "INSERT INTO photo_index (mediaStoreId, dateTakenUtc, dateModified, bucketId) VALUES (1, 100, 200, 300), (2, NULL, 0, NULL)",
                )
            db.execSQL("INSERT INTO favorites (mediaStoreId, addedAt) VALUES (1, 10)")
            db.execSQL("INSERT INTO albums (id, name, customCoverMediaStoreId, createdAt) VALUES (7, '여행', 2, 20)")
            db.execSQL("INSERT INTO album_members (albumId, mediaStoreId, addedAt) VALUES (7, 1, 30), (7, 2, 31)")
        }

        helper.runMigrationsAndValidate(TEST_DB, 4, true, AddTags).use { db ->
            fun rows(sql: String) =
                db.query(sql).use { c ->
                    buildList { while (c.moveToNext()) add((0 until c.columnCount).joinToString("|") { c.getString(it) ?: "-" }) }
                }
            rows("SELECT mediaStoreId, dateTakenUtc, dateModified, bucketId FROM photo_index ORDER BY 1") shouldBe
                listOf("1|100|200|300", "2|-|0|-")
            rows("SELECT mediaStoreId, addedAt FROM favorites") shouldBe listOf("1|10")
            rows("SELECT id, name, customCoverMediaStoreId, createdAt FROM albums") shouldBe listOf("7|여행|2|20")
            rows("SELECT albumId, mediaStoreId, addedAt FROM album_members ORDER BY 2") shouldBe listOf("7|1|30", "7|2|31")
            rows("SELECT * FROM photo_place") shouldBe emptyList()
            rows("SELECT * FROM tags") shouldBe emptyList()
        }
    }

    @Test
    fun version_2_places_survive_the_move_to_version_3() {
        helper.createDatabase(TEST_DB, 2).use { db ->
            db
                .execSQL(
                    "INSERT INTO photo_place (mediaStoreId, dateModified, latitude, longitude, failedReads) VALUES (1, 200, 1.5, 2.5, 0)",
                )
        }
        helper.runMigrationsAndValidate(TEST_DB, 3, true).use { db ->
            db.query("SELECT mediaStoreId, dateModified, latitude, longitude FROM photo_place").use { c ->
                c.moveToNext() shouldBe true
                (0 until 4).map(c::getDouble) shouldBe listOf(1.0, 200.0, 1.5, 2.5)
            }
        }
    }

    /** 앱이 데이터베이스를 여는 길 그대로 옮긴다. 이전을 넣지 않았으면 여기서 실패한다. */
    @Test
    fun the_app_opens_a_version_3_database_with_its_records_and_can_tag_them() =
        runBlocking<Unit> {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            helper.createDatabase(TEST_DB, 3).use { db ->
                db.execSQL("INSERT INTO photo_index (mediaStoreId, dateTakenUtc, dateModified, bucketId) VALUES (1, 100, 200, 300)")
                db
                    .execSQL(
                        "INSERT INTO photo_place (mediaStoreId, dateModified, latitude, longitude, failedReads) VALUES (1, 200, 1.5, 2.5, 0)",
                    )
                db.execSQL("INSERT INTO favorites (mediaStoreId, addedAt) VALUES (1, 10), (2, 11)")
                db.execSQL("INSERT INTO albums (id, name, customCoverMediaStoreId, createdAt) VALUES (7, '여행', 2, 20), (9, '가족', NULL, 21)")
                db.execSQL("INSERT INTO album_members (albumId, mediaStoreId, addedAt) VALUES (7, 1, 30), (7, 2, 31), (9, 1, 32)")
            }

            val db = AppDatabase.open(context, TEST_DB)
            try {
                db.favoriteDao().favoriteIdsFlow().first() shouldBe listOf(2L, 1L)
                db.albumDao().allAlbumsFlow().first() shouldBe
                    listOf(AlbumEntity(9L, "가족", null, 21L), AlbumEntity(7L, "여행", 2L, 20L))
                db.albumDao().allMembersFlow().first() shouldContainExactlyInAnyOrder
                    listOf(AlbumMemberEntity(7L, 1L, 30L), AlbumMemberEntity(7L, 2L, 31L), AlbumMemberEntity(9L, 1L, 32L))
                db.photoIndexDao().allIdsForSync() shouldBe listOf(1L)

                val tag = db.tagDao().create(TagPath("with/family"))
                db.tagDao().addMembers(listOf(TagMemberEntity(tag.id, 1L)))
                db.tagDao().referencedIds() shouldBe listOf(1L)
            } finally {
                db.close()
                context.deleteDatabase(TEST_DB)
            }
        }

    @Test
    fun fresh_database_open_succeeds() {
        val db =
            Room
                .databaseBuilder(
                    InstrumentationRegistry.getInstrumentation().targetContext,
                    AppDatabase::class.java,
                    TEST_DB_FRESH,
                ).openHelperFactory(FrameworkSQLiteOpenHelperFactory())
                .build()
        db.openHelper.writableDatabase.use { /* touch to confirm */ }
        db.close()
    }

    companion object {
        private const val TEST_DB = "zk_gallery_migration_test.db"
        private const val TEST_DB_FRESH = "zk_gallery_migration_fresh.db"
    }
}
