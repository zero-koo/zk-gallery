package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.Photo
import com.zerokoo.gallery.feature.viewer.ViewerActions

/** 눌러도 아무 일이 없는 단추들. 정보만 [details] 를 준다. */
fun noViewerActions(
    details: suspend (Long) -> Photo? = { null },
    onRemoveFromAlbum: ((Long) -> Unit)? = null,
    onShow: (Long) -> Unit = {},
) = ViewerActions(
    onToggleBars = {},
    onShow = onShow,
    onBack = {},
    onShare = {},
    onSetFavorite = { _, _ -> },
    onTrash = {},
    details,
    onRemoveFromAlbum,
)
