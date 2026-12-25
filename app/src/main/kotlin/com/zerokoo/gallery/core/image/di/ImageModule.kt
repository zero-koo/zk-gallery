package com.zerokoo.gallery.core.image.di

import android.content.Context
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.key.Keyer
import coil3.memory.MemoryCache
import com.zerokoo.gallery.core.image.AndroidPhotoDecoder
import com.zerokoo.gallery.core.image.FileDiskCache
import com.zerokoo.gallery.core.image.PhotoDecoder
import com.zerokoo.gallery.core.image.RemakeLostThumbnail
import com.zerokoo.gallery.core.image.Thumbnail
import com.zerokoo.gallery.core.image.ThumbnailCache
import com.zerokoo.gallery.core.image.ThumbnailFetcher
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import okio.Path.Companion.toOkioPath
import javax.inject.Singleton

private const val DISK_CACHE_BYTES = 100L * 1024 * 1024
private const val MEMORY_CACHE_PERCENT = 0.15
private const val READERS = 6
private const val DECODERS = 4

@Module
@InstallIn(SingletonComponent::class)
object ImageModule {
    @Provides
    fun providePhotoDecoder(
        @ApplicationContext ctx: Context,
    ): PhotoDecoder = AndroidPhotoDecoder(ctx.contentResolver)

    @Provides @Singleton
    fun provideDiskCache(
        @ApplicationContext ctx: Context,
    ): DiskCache = FileDiskCache(ctx.cacheDir.resolve("thumbnails").toOkioPath(), maxSize = DISK_CACHE_BYTES)

    @Provides @Singleton
    fun provideThumbnailCache(disk: DiskCache): ThumbnailCache = ThumbnailCache(disk)

    @Provides @Singleton
    fun provideImageLoader(
        @ApplicationContext ctx: Context,
        disk: DiskCache,
        thumbnails: ThumbnailCache,
    ): ImageLoader {
        // 한꺼번에 물으면 MediaStore 가 밀려, 지나간 칸을 만드느라 멈춘 자리의 칸이 늦게 나온다.
        // Coil 의 fetcherCoroutineContext 에 걸면, 그만둔 칸도 읽던 것이 끝나야 자리를 얻어 끝난다.
        val reading = Dispatchers.IO.limitedParallelism(READERS)
        return ImageLoader
            .Builder(ctx)
            // Coil 의 기본값은 전체 화면이 쓸 메모리를 남기지 않는다.
            .memoryCache { MemoryCache.Builder().maxSizePercent(ctx, MEMORY_CACHE_PERCENT).build() }
            .diskCache(disk)
            .components {
                add(RemakeLostThumbnail(disk, Dispatchers.IO))
                add(ThumbnailFetcher.Factory(ctx.contentResolver, thumbnails, reading))
                add(Keyer<Thumbnail> { thumbnail, _ -> thumbnail.key })
            }.decoderCoroutineContext(Dispatchers.IO.limitedParallelism(DECODERS))
            .build()
    }
}
