package com.zerokoo.gallery.core.image

import coil3.disk.DiskCache
import coil3.intercept.Interceptor
import coil3.request.ErrorResult
import coil3.request.ImageResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/**
 * 디스크에 둔 썸네일을 풀지 못하면 지우고 한 번 다시 만든다.
 * 캐시가 자리를 비우며 방금 연 파일을 지울 수 있고, 끝은 멀쩡한데 가운데가 깨진 파일이 있을 수 있다. 다 적히지 않은 것은 [ThumbnailCache] 가 먼저 가려낸다.
 */
class RemakeLostThumbnail(
    private val disk: DiskCache,
    private val dispatcher: CoroutineDispatcher,
) : Interceptor {
    override suspend fun intercept(chain: Interceptor.Chain): ImageResult {
        val result = chain.proceed()
        val thumbnail = chain.request.data as? Thumbnail
        if (result !is ErrorResult || thumbnail == null) return result
        val removed = withContext(dispatcher) { disk.remove(thumbnail.key) }
        return if (removed || result.throwable is FileNotFoundException) chain.proceed() else result
    }
}
