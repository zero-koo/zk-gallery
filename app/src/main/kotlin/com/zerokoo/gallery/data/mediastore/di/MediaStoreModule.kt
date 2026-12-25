package com.zerokoo.gallery.data.mediastore.di

import android.content.Context
import com.zerokoo.gallery.data.mediastore.AndroidMediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.AndroidPlaceReader
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.PlaceReader
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MediaStoreModule {
    @Provides @Singleton
    fun providePhotoSource(
        @ApplicationContext context: Context,
    ): MediaStorePhotoSource = AndroidMediaStorePhotoSource(context)

    @Provides @Singleton
    fun providePlaceReader(
        @ApplicationContext context: Context,
    ): PlaceReader = AndroidPlaceReader(context)
}
