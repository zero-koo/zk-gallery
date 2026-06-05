package com.zerokoo.gallery.core.common.di

import com.zerokoo.gallery.core.common.DefaultDispatcherProvider
import com.zerokoo.gallery.core.common.DefaultTimeProvider
import com.zerokoo.gallery.core.common.DispatcherProvider
import com.zerokoo.gallery.core.common.TimeProvider
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object CommonModule {

    @Provides @Singleton
    fun provideDispatcherProvider(): DispatcherProvider = DefaultDispatcherProvider

    @Provides @Singleton
    fun provideTimeProvider(): TimeProvider = DefaultTimeProvider
}
