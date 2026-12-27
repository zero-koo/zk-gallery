package com.zerokoo.gallery.feature.albums

import com.zerokoo.gallery.data.model.Tag
import com.zerokoo.gallery.data.model.TagPath

/** 태그 목록의 한 줄. [depth] 는 위에 있는 태그의 수다. */
data class TagRow(
    val tag: Tag,
    val depth: Int,
    val hasLower: Boolean,
)

/** 펼친 태그([open]) 아래의 것까지. 받은 태그는 위의 것 바로 뒤에 그 아래의 것이 온다. */
fun List<Tag>.rows(open: Set<Long>): List<TagRow> {
    var closed: TagPath? = null
    return mapIndexedNotNull { index, tag ->
        if (closed?.let(tag.path::isUnder) == true) return@mapIndexedNotNull null
        closed = tag.path.takeIf { tag.id !in open }
        TagRow(tag, depth = tag.path.names.size - 1, hasLower = getOrNull(index + 1)?.path?.isUnder(tag.path) == true)
    }
}
