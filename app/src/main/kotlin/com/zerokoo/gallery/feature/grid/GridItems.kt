package com.zerokoo.gallery.feature.grid

import androidx.collection.MutableLongIntMap
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.model.filter

/**
 * 격자에 놓이는 순서. 달마다 머리글 한 칸 뒤에 그 달의 사진이 온다. 자리는 머리글까지 센 번호다.
 * 하루의 사진처럼 화면의 제목이 이미 때를 말하면 [hasHeaders] 를 끈다.
 */
data class GridItems(
    val photos: PhotosByMonth,
    val hasHeaders: Boolean = true,
) {
    val headersPerMonth: Int get() = if (hasHeaders) 1 else 0

    /** 달마다 첫 자리. 머리글이 있으면 머리글의 자리다. */
    private val starts: IntArray = IntArray(photos.months.size)

    /** HashMap 은 사진마다 객체 셋을 든다. */
    private val itemOfPhoto: MutableLongIntMap
    val size: Int

    init {
        var next = 0
        itemOfPhoto = MutableLongIntMap(photos.months.sumOf { it.photos.size })
        photos.months.forEachIndexed { month, (_, inMonth) ->
            starts[month] = next
            next += headersPerMonth
            inMonth.forEach { itemOfPhoto.set(it.mediaStoreId, next++) }
        }
        size = next
    }

    val photoCount: Int get() = itemOfPhoto.size

    fun photoIds(): Set<Long> = photos.months.flatMapTo(HashSet()) { month -> month.photos.map { it.mediaStoreId } }

    fun startOf(month: Int): Int = starts[month]

    fun itemOf(photoId: Long): Int? = itemOfPhoto.getOrDefault(photoId, -1).takeIf { it >= 0 }

    /** 그 자리가 든 달의 순번. */
    fun monthOf(item: Int): Int = starts.binarySearch(item).let { if (it >= 0) it else -it - 2 }

    /** 머리글의 자리면 null. */
    fun photoAt(item: Int): GridPhoto? {
        val month = monthOf(item)
        return photos.months[month].photos.getOrNull(item - starts[month] - headersPerMonth)
    }

    fun without(ids: Set<Long>): GridItems {
        if (ids.none { it in itemOfPhoto }) return this
        return copy(photos = photos.filter { it.mediaStoreId !in ids })
    }

    /** [old] 의 [item] 에 있던 사진의 지금 자리. 없어졌으면 그 뒤에서, 뒤에도 없으면 앞에서 가장 가까운 사진이다. */
    fun placeOf(
        old: GridItems,
        item: Int,
    ): Int? =
        ((item until old.size).asSequence() + (item - 1 downTo 0).asSequence())
            .firstNotNullOfOrNull { old.photoAt(it)?.let { photo -> itemOf(photo.mediaStoreId) } }
}
