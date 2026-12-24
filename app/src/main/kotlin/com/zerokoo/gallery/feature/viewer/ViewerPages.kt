package com.zerokoo.gallery.feature.viewer

import com.zerokoo.gallery.data.model.GridPhoto
import java.time.ZoneId

/** 넘겨 보는 한 장. [photo] 가 null 이면 보는 중에 없어진 사진이다. */
data class ViewerPage(val id: Long, val photo: GridPhoto?)

/** 들어온 격자의 순서. [current] 는 보고 있던 장의 자리다. 하나 남은 사진을 휴지통으로 보내면 장이 없다. */
data class ViewerPages(val zone: ZoneId, val pages: List<ViewerPage>, val current: Int) {

    companion object {
        /**
         * 새로 읽은 [photos] 로 바꾸되 보던 장을 남긴다. 보던 사진이 없어졌으면 [old] 에서 다음에 있던 사진의 앞에 빈 장을 둔다.
         * 말없이 옆 사진으로 넘어가면 다른 사진을 지우거나 보낼 수 있다. 여기서 휴지통으로 보낸 것([isTrashed])이면 그다음 사진을 본다.
         */
        fun of(zone: ZoneId, photos: List<GridPhoto>, currentId: Long, old: ViewerPages?, isTrashed: Boolean = false): ViewerPages {
            val pages = photos.mapTo(ArrayList(photos.size + 1)) { ViewerPage(it.mediaStoreId, it) }
            var current = pages.indexOfFirst { it.id == currentId }
            if (current < 0) {
                current = placeAmong(pages, currentId, old)
                if (isTrashed) current = current.coerceIn(0, maxOf(0, pages.lastIndex)) else pages.add(current, ViewerPage(currentId, photo = null))
            }
            return ViewerPages(zone, pages, current)
        }

        private fun placeAmong(pages: List<ViewerPage>, id: Long, old: ViewerPages?): Int {
            if (old == null) return 0
            val was = old.pages.indexOfFirst { it.id == id }
            if (was < 0) return 0
            val places = HashMap<Long, Int>(pages.size)
            pages.forEachIndexed { place, page -> places[page.id] = place }
            for (i in was + 1..old.pages.lastIndex) places[old.pages[i].id]?.let { return it }
            for (i in was - 1 downTo 0) places[old.pages[i].id]?.let { return it + 1 }
            return 0
        }
    }
}
