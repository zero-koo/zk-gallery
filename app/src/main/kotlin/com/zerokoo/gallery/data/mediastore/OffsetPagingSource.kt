package com.zerokoo.gallery.data.mediastore

import androidx.paging.PagingSource
import androidx.paging.PagingState
import java.io.IOException
import java.util.Collections
import java.util.WeakHashMap

/**
 * 순서가 정해진 목록을 자리로 나누어 읽는다. 앞으로 갈 때와 새로 읽을 때의 열쇠는 첫 사진의 자리이고,
 * 뒤로 갈 때의 열쇠는 이미 읽은 첫 사진의 자리다. 그래서 읽는 크기가 달라도 빠지거나 겹치지 않는다.
 *
 * 목록이 바뀌면 자리도 밀린다. 첫 쪽을 읽은 뒤로 [version] 이 달라졌으면 이어 붙이지 않고 새로 읽게 한다.
 *
 * @param version 목록의 판. 알 수 없으면 null.
 * @param read 주어진 자리부터 최대 그 수만큼. 끝까지 읽지 못하면 null.
 */
internal class OffsetPagingSource<T : Any>(
    private val version: suspend () -> String?,
    private val read: suspend (offset: Int, limit: Int) -> List<T>?,
) : PagingSource<Int, T>() {

    private var firstVersion: String? = null

    override suspend fun load(params: LoadParams<Int>): LoadResult<Int, T> {
        if (params is LoadParams.Refresh) firstVersion = version()
        val key = params.key ?: 0
        var start = if (params is LoadParams.Prepend) (key - params.loadSize).coerceAtLeast(0) else key
        val limit = if (params is LoadParams.Prepend) key - start else params.loadSize
        var items = read(start, limit) ?: return unanswered()
        // 보던 자리보다 사진이 줄었으면 남은 사진이 나올 때까지 앞으로 간다.
        while (params is LoadParams.Refresh && items.isEmpty() && start > 0) {
            start = (start - limit).coerceAtLeast(0)
            items = read(start, limit) ?: return unanswered()
        }
        // 첫 쪽은 홀로 온전하다. 사진이 잇달아 들어오는 동안에도 화면이 비지 않도록 그대로 보여 준다.
        if (params !is LoadParams.Refresh && version() != firstVersion) return LoadResult.Invalid()
        return LoadResult.Page(
            data = items,
            prevKey = start.takeIf { it > 0 },
            nextKey = (start + items.size).takeIf { items.size == limit },
        )
    }

    private fun unanswered() = LoadResult.Error<Int, T>(IOException("MediaStore did not return every row"))

    override fun getRefreshKey(state: PagingState<Int, T>): Int? {
        // 앞자리를 비워 두지 않으므로 anchorPosition 은 읽은 첫 사진부터 센 자리다.
        val anchor = state.anchorPosition ?: return null
        val firstLoaded = state.pages.firstOrNull()?.prevKey ?: 0
        return (firstLoaded + anchor - state.config.initialLoadSize / 2).coerceAtLeast(0)
    }
}

/** 만들어 준 격자의 읽기를 기억했다가 한꺼번에 새로 읽게 한다. */
internal class LivePagingSources {

    /** 닫힌 화면의 읽기는 무효가 되지 않은 채 버려지므로 약하게 잡는다. */
    private val live = Collections.newSetFromMap(WeakHashMap<PagingSource<*, *>, Boolean>())

    fun <K : Any, V : Any> track(source: PagingSource<K, V>): PagingSource<K, V> {
        synchronized(live) { live += source }
        return source
    }

    fun invalidateAll() {
        val sources = synchronized(live) { live.toList().also { live.clear() } }
        sources.forEach { it.invalidate() }
    }
}
