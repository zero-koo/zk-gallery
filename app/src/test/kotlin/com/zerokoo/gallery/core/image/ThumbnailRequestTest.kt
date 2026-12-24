package com.zerokoo.gallery.core.image

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.asImage
import coil3.memory.MemoryCache
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ThumbnailRequestTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val loader = ImageLoader.Builder(context).memoryCache { MemoryCache.Builder().maxSizeBytes(1_000_000L).build() }.build()
    private val large = Thumbnail(Uri.parse("content://media/1"), modifiedUtc = 1L, ThumbnailSize.Large)

    @Test fun `메모리에 다른 크기만 있으면 그것을 먼저 보여 준다`() {
        thumbnailRequest(context, loader, large).placeholderMemoryCacheKey shouldBe null

        val small = MemoryCache.Key(large.copy(size = ThumbnailSize.Small).key)
        loader.memoryCache!![small] = MemoryCache.Value(Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888).asImage())

        thumbnailRequest(context, loader, large).placeholderMemoryCacheKey shouldBe small
        thumbnailRequest(context, loader, large.copy(modifiedUtc = 2L)).placeholderMemoryCacheKey shouldBe null
    }
}
