package com.zerokoo.gallery.data.room.di

import android.content.Context
import androidx.room.Room
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RoomModule {
    @Provides @Singleton
    fun provideAppDatabase(
        @ApplicationContext context: Context,
    ): AppDatabase = Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME).build()

    @Provides fun providePhotoIndexDao(db: AppDatabase): PhotoIndexDao = db.photoIndexDao()

    @Provides fun providePhotoPlaceDao(db: AppDatabase): PhotoPlaceDao = db.photoPlaceDao()

    @Provides fun provideFavoriteDao(db: AppDatabase): FavoriteDao = db.favoriteDao()

    @Provides fun provideAlbumDao(db: AppDatabase): AlbumDao = db.albumDao()
}
