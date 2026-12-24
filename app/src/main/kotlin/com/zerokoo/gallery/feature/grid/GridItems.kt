package com.zerokoo.gallery.feature.grid

import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotosByMonth

/** 격자에 놓이는 순서. 달마다 머리글 한 칸 뒤에 그 달의 사진이 온다. 자리는 머리글까지 센 번호다. */
data class GridItems(val photos: PhotosByMonth) {

    /** 달마다 머리글의 자리. */
    private val headers: IntArray = IntArray(photos.months.size)
    private val itemOfPhoto: Map<Long, Int>
    val size: Int

    init {
        var next = 0
        itemOfPhoto = HashMap()
        photos.months.forEachIndexed { month, (_, inMonth) ->
            headers[month] = next++
            inMonth.forEach { itemOfPhoto[it.mediaStoreId] = next++ }
        }
        size = next
    }

    val photoCount: Int get() = size - headers.size

    fun headerOf(month: Int): Int = headers[month]

    fun itemOf(photoId: Long): Int? = itemOfPhoto[photoId]

    /** 그 자리가 든 달의 순번. */
    fun monthOf(item: Int): Int = headers.binarySearch(item).let { if (it >= 0) it else -it - 2 }

    /** 머리글의 자리면 null. */
    fun photoAt(item: Int): GridPhoto? {
        val month = monthOf(item)
        return photos.months[month].photos.getOrNull(item - headers[month] - 1)
    }

    /** [old] 의 [item] 에 있던 사진의 지금 자리. 없어졌으면 그 뒤에서, 뒤에도 없으면 앞에서 가장 가까운 사진이다. */
    fun placeOf(old: GridItems, item: Int): Int? =
        ((item until old.size).asSequence() + (item - 1 downTo 0).asSequence())
            .firstNotNullOfOrNull { old.photoAt(it)?.let { photo -> itemOf(photo.mediaStoreId) } }
}
