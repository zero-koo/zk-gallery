package com.zerokoo.gallery.feature.grid

import androidx.collection.MutableLongIntMap
import com.zerokoo.gallery.data.model.GridPhoto
import com.zerokoo.gallery.data.model.PhotosByDay
import com.zerokoo.gallery.data.model.filter
import java.time.LocalDate

/** 격자에 놓이는 순서. 날마다 그날의 사진 뒤에 틈 한 칸이 온다. 자리는 틈까지 센 번호다. */
data class GridItems(
    val photos: PhotosByDay,
) {
    /** 날마다 첫 사진의 자리. */
    private val starts: IntArray = IntArray(photos.days.size)

    /** HashMap 은 사진마다 객체 셋을 든다. */
    private val itemOfPhoto: MutableLongIntMap
    val size: Int

    init {
        var next = 0
        itemOfPhoto = MutableLongIntMap(photos.days.sumOf { it.photos.size })
        photos.days.forEachIndexed { day, (_, inDay) ->
            starts[day] = next
            inDay.forEach { itemOfPhoto[it.mediaStoreId] = next++ }
            next++
        }
        size = next
    }

    val photoCount: Int get() = itemOfPhoto.size

    fun photoIds(): Set<Long> = photos.days.flatMapTo(HashSet()) { day -> day.photos.map { it.mediaStoreId } }

    fun photosOf(day: Int): List<GridPhoto> = photos.days[day].photos

    fun startOf(day: Int): Int = starts[day]

    fun itemOf(photoId: Long): Int? = itemOfPhoto.getOrDefault(photoId, -1).takeIf { it >= 0 }

    /** 그 자리가 든 날의 순번. */
    fun dayOf(item: Int): Int = starts.binarySearch(item).let { if (it >= 0) it else -it - 2 }

    /** 그 자리가 든 날. 「날짜 모름」이면 null. */
    fun dateOf(item: Int): LocalDate? = photos.days[dayOf(item)].date

    /** 틈이면 null. */
    fun photoAt(item: Int): GridPhoto? {
        val day = dayOf(item)
        return photosOf(day).getOrNull(item - starts[day])
    }

    /** 날과 날 사이인지. */
    fun isGap(item: Int): Boolean = photoAt(item) == null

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
