package com.zerokoo.gallery.data.room

import androidx.room.Database
import androidx.room.RoomDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.entity.AlbumEntity
import com.zerokoo.gallery.data.room.entity.AlbumMemberEntity
import com.zerokoo.gallery.data.room.entity.FavoriteEntity
import com.zerokoo.gallery.data.room.entity.PhotoIndexEntity

@Database(
    entities = [
        FavoriteEntity::class,
        AlbumEntity::class,
        AlbumMemberEntity::class,
        PhotoIndexEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun favoriteDao(): FavoriteDao
    abstract fun albumDao(): AlbumDao
    abstract fun photoIndexDao(): PhotoIndexDao

    companion object {
        const val NAME = "gallery.db"
    }
}
