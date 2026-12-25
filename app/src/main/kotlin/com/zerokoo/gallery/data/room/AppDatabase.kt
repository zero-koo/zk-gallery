package com.zerokoo.gallery.data.room

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity
import com.zerokoo.gallery.data.room.entity.PhotoPlaceEntity

@Database(
    entities = [
        FavoriteEntity::class,
        AlbumEntity::class,
        AlbumMemberEntity::class,
        PhotoIndexEntity::class,
        PhotoPlaceEntity::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao

    abstract fun albumDao(): AlbumDao

    abstract fun photoIndexDao(): PhotoIndexDao

    abstract fun photoPlaceDao(): PhotoPlaceDao

    companion object {
        const val NAME = "gallery.db"
    }
}
