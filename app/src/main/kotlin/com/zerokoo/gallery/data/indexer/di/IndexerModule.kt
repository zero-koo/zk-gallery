package com.zerokoo.gallery.data.indexer.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.work.WorkManager
import com.zerokoo.gallery.data.indexer.GenerationToken
import com.zerokoo.gallery.data.indexer.MediaStoreContentObserver
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import com.zerokoo.gallery.data.indexer.PlaceIndexWorker
import com.zerokoo.gallery.data.indexer.PlaceIndexer
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.mediastore.PlaceReader
import com.zerokoo.gallery.data.room.AppDatabase
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object IndexerModule {
    @Provides @Singleton
    fun providePreferencesDataStore(
        @ApplicationContext ctx: Context,
    ): DataStore<Preferences> {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        return PreferenceDataStoreFactory.create(scope = scope) {
            File(ctx.filesDir, "datastore/gallery_prefs.preferences_pb").apply {
                parentFile?.mkdirs()
            }
        }
    }

    @Provides @Singleton
    fun provideGenerationToken(dataStore: DataStore<Preferences>): GenerationToken = GenerationToken(dataStore)

    @Provides @Singleton
    fun providePhotoIndexer(
        source: MediaStorePhotoSource,
        db: AppDatabase,
        photoIndexDao: PhotoIndexDao,
        favoriteDao: FavoriteDao,
        albumDao: AlbumDao,
        token: GenerationToken,
    ): PhotoIndexer = PhotoIndexer(source, db, photoIndexDao, favoriteDao, albumDao, generationToken = token)

    @Provides @Singleton
    fun providePlaceIndexer(
        @ApplicationContext ctx: Context,
        reader: PlaceReader,
        db: AppDatabase,
        dataStore: DataStore<Preferences>,
    ): PlaceIndexer =
        PlaceIndexer(reader, db, dataStore, startReading = { anew -> PlaceIndexWorker.start(WorkManager.getInstance(ctx), anew) })

    @Provides @Singleton
    fun provideMediaStoreObserver(
        @ApplicationContext ctx: Context,
        indexer: PhotoIndexer,
        places: PlaceIndexer,
    ): MediaStoreContentObserver = MediaStoreContentObserver(ctx, indexer, places)
}
