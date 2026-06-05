package com.zerokoo.gallery.room

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.zerokoo.gallery.data.room.AppDatabase
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationScaffoldTest {

    @get:Rule
    val helper: MigrationTestHelper = MigrationTestHelper(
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
    fun fresh_database_open_succeeds() {
        val db = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            AppDatabase::class.java,
            TEST_DB_FRESH,
        ).openHelperFactory(FrameworkSQLiteOpenHelperFactory()).build()
        db.openHelper.writableDatabase.use { /* touch to confirm */ }
        db.close()
    }

    companion object {
        private const val TEST_DB = "zk_gallery_migration_test.db"
        private const val TEST_DB_FRESH = "zk_gallery_migration_fresh.db"
    }
}
