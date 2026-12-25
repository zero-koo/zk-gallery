package com.zerokoo.gallery.core.image

import android.content.Context
import androidx.core.graphics.createBitmap
import androidx.core.net.toUri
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
    private val large = Thumbnail("content://media/1".toUri(), modifiedUtc = 1L, ThumbnailSize.Large)

    @Test fun `메모리에 다른 크기만 있으면 그것을 먼저 보여 준다`() {
        thumbnailRequest(context, loader, large).placeholderMemoryCacheKey shouldBe null

        val small = MemoryCache.Key(large.copy(size = ThumbnailSize.Small).key)
        loader.memoryCache!![small] = MemoryCache.Value(createBitmap(4, 4).asImage())

        thumbnailRequest(context, loader, large).placeholderMemoryCacheKey shouldBe small
        thumbnailRequest(context, loader, large.copy(modifiedUtc = 2L)).placeholderMemoryCacheKey shouldBe null
    }

    @Test fun `띠는 메모리에 있는 가장 작은 것을 쓰고, 없으면 가장 작은 크기로 만든다`() {
        fun atHand() = thumbnailAtHand(loader, large.uri, large.modifiedUtc).size
        atHand() shouldBe ThumbnailSize.Small

        for (size in listOf(ThumbnailSize.Large, ThumbnailSize.Medium)) {
            loader.memoryCache!![MemoryCache.Key(large.copy(size = size).key)] = MemoryCache.Value(createBitmap(4, 4).asImage())
            atHand() shouldBe size
        }
    }
}
