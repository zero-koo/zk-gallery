package com.zerokoo.gallery.data.room

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import com.zerokoo.gallery.data.room.dao.TagDao
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity
import com.zerokoo.gallery.data.room.entity.TagEntity
import com.zerokoo.gallery.data.room.entity.TagMemberEntity

@Database(
    entities = [
        FavoriteEntity::class,
        AlbumEntity::class,
        AlbumMemberEntity::class,
        PhotoIndexEntity::class,
        PhotoPlaceEntity::class,
        TagEntity::class,
        TagMemberEntity::class,
    ],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao

    abstract fun albumDao(): AlbumDao

    abstract fun photoIndexDao(): PhotoIndexDao

    abstract fun photoPlaceDao(): PhotoPlaceDao

    abstract fun tagDao(): TagDao

    companion object {
        const val NAME = "gallery.db"

        /** 즐겨찾기와 내 앨범, 태그는 다시 만들 수 없다. 옮기지 못하면 버리지 않고 실패한다. */
        fun open(
            context: Context,
            name: String = NAME,
        ): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, name).addMigrations(AddTags).build()
    }
}

/** 태그의 표 둘을 더한다. 있던 표는 건드리지 않는다. */
internal object AddTags : Migration(startVersion = 3, endVersion = 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `tags` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `path` TEXT NOT NULL, `key` TEXT NOT NULL)",
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_tags_key` ON `tags` (`key`)")
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `tag_members` (
                `tagId` INTEGER NOT NULL, `mediaStoreId` INTEGER NOT NULL, PRIMARY KEY(`tagId`, `mediaStoreId`),
                FOREIGN KEY(`tagId`) REFERENCES `tags`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_tag_members_mediaStoreId` ON `tag_members` (`mediaStoreId`)")
    }
}
