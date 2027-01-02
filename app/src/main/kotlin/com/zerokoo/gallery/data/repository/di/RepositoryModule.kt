package com.zerokoo.gallery.data.repository.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.work.WorkManager
import com.zerokoo.gallery.core.ads.HAS_ADS
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.billing.GooglePlayStore
import com.zerokoo.gallery.data.crash.CrashHandler
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import com.zerokoo.gallery.data.indexer.PlaceIndexer
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.repository.AdFreeRepository
import com.zerokoo.gallery.data.repository.AdFreeRepositoryImpl
import com.zerokoo.gallery.data.repository.AlbumRepository
import com.zerokoo.gallery.data.repository.AlbumRepositoryImpl
import com.zerokoo.gallery.data.repository.AndroidPhotoMutations
import com.zerokoo.gallery.data.repository.CalendarRepository
import com.zerokoo.gallery.data.repository.CalendarRepositoryImpl
import com.zerokoo.gallery.data.repository.CrashLogRepository
import com.zerokoo.gallery.data.repository.CrashLogRepositoryImpl
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.FavoritesRepositoryImpl
import com.zerokoo.gallery.data.repository.GridSettingsRepository
import com.zerokoo.gallery.data.repository.GridSettingsRepositoryImpl
import com.zerokoo.gallery.data.repository.HiddenPhotos
import com.zerokoo.gallery.data.repository.IndexRepository
import com.zerokoo.gallery.data.repository.IndexRepositoryImpl
import com.zerokoo.gallery.data.repository.LicenseRepository
import com.zerokoo.gallery.data.repository.LicenseRepositoryImpl
import com.zerokoo.gallery.data.repository.NoAdsRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.PhotoRepositoryImpl
import com.zerokoo.gallery.data.repository.PlaceRepository
import com.zerokoo.gallery.data.repository.PlaceRepositoryImpl
import com.zerokoo.gallery.data.repository.TagRepository
import com.zerokoo.gallery.data.repository.TagRepositoryImpl
import com.zerokoo.gallery.data.repository.ThemeRepository
import com.zerokoo.gallery.data.repository.ThemeRepositoryImpl
import com.zerokoo.gallery.data.repository.TrashRepository
import com.zerokoo.gallery.data.repository.TrashRepositoryImpl
import com.zerokoo.gallery.data.repository.dateChangeFlow
import com.zerokoo.gallery.data.repository.deviceZoneEachDay
import com.zerokoo.gallery.data.repository.deviceZoneFlow
import com.zerokoo.gallery.data.room.dao.AlbumDao
import com.zerokoo.gallery.data.room.dao.FavoriteDao
import com.zerokoo.gallery.data.room.dao.PhotoIndexDao
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import com.zerokoo.gallery.data.room.dao.TagDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.map
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object RepositoryModule {
    @Provides @Singleton
    fun provideAndroidPhotoMutations(
        @ApplicationContext ctx: Context,
    ): AndroidPhotoMutations = AndroidPhotoMutations(ctx.contentResolver)

    @Provides @Singleton
    fun provideIndexRepository(
        @ApplicationContext ctx: Context,
        indexer: PhotoIndexer,
        places: PlaceIndexer,
    ): IndexRepository = IndexRepositoryImpl(indexer, places, workManager = { WorkManager.getInstance(ctx) })

    @Provides @Singleton
    fun providePhotoRepository(
        @ApplicationContext ctx: Context,
        source: MediaStorePhotoSource,
        favoriteDao: FavoriteDao,
        time: TimeProvider,
        mutations: AndroidPhotoMutations,
    ): PhotoRepository = PhotoRepositoryImpl(source, favoriteDao, time, deviceZoneEachDay(ctx), mutations)

    @Provides @Singleton
    fun provideGridSettingsRepository(dataStore: DataStore<Preferences>): GridSettingsRepository = GridSettingsRepositoryImpl(dataStore)

    @Provides @Singleton
    fun provideFavoritesRepository(
        favoriteDao: FavoriteDao,
        time: TimeProvider,
    ): FavoritesRepository = FavoritesRepositoryImpl(favoriteDao, time)

    @Provides @Singleton
    fun provideAlbumRepository(
        @ApplicationContext ctx: Context,
        source: MediaStorePhotoSource,
        albumDao: AlbumDao,
        time: TimeProvider,
    ): AlbumRepository = AlbumRepositoryImpl(source, albumDao, time, deviceZoneEachDay(ctx))

    @Provides @Singleton
    fun provideTagRepository(
        source: MediaStorePhotoSource,
        tagDao: TagDao,
    ): TagRepository = TagRepositoryImpl(source, tagDao)

    @Provides @Singleton
    fun provideTrashRepository(
        @ApplicationContext ctx: Context,
        source: MediaStorePhotoSource,
        time: TimeProvider,
        mutations: AndroidPhotoMutations,
    ): TrashRepository = TrashRepositoryImpl(source, time, deviceZoneEachDay(ctx), mutations)

    @Provides @Singleton
    fun provideCalendarRepository(
        @ApplicationContext ctx: Context,
        photoIndexDao: PhotoIndexDao,
        time: TimeProvider,
        hidden: HiddenPhotos,
    ): CalendarRepository =
        CalendarRepositoryImpl(photoIndexDao, time, deviceZoneFlow(ctx), dateChangeFlow(ctx), hidden.state.map { it.inGrids })

    @Provides @Singleton
    fun providePlaceRepository(
        @ApplicationContext ctx: Context,
        places: PlaceIndexer,
        dao: PhotoPlaceDao,
        time: TimeProvider,
        hidden: HiddenPhotos,
    ): PlaceRepository = PlaceRepositoryImpl(places, dao, time, deviceZoneEachDay(ctx), hidden.state.map { it.inGrids })

    @Provides @Singleton
    fun provideThemeRepository(
        @ApplicationContext ctx: Context,
    ): ThemeRepository = ThemeRepositoryImpl(ctx)

    @Provides @Singleton
    fun provideAdFreeRepository(
        @ApplicationContext ctx: Context,
    ): AdFreeRepository = if (HAS_ADS) AdFreeRepositoryImpl(ctx, GooglePlayStore(ctx)) else NoAdsRepository

    @Provides @Singleton
    fun provideCrashLogRepository(handler: CrashHandler): CrashLogRepository = CrashLogRepositoryImpl(handler)

    @Provides @Singleton
    fun provideLicenseRepository(
        @ApplicationContext ctx: Context,
    ): LicenseRepository = LicenseRepositoryImpl(ctx)
}
