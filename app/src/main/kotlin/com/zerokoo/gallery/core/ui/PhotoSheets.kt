package com.zerokoo.gallery.core.ui

import androidx.compose.runtime.Composable

/** 사진을 넣을 내 앨범을 고르는 판. 넣었으면 알릴 글을 [onClose] 에 주고, 그만두었으면 null 을 준다. */
typealias AlbumPicker = @Composable (photoIds: Set<Long>, onClose: (added: String?) -> Unit) -> Unit

/** 사진에 태그를 달고 떼는 판. */
typealias TagEditor = @Composable (photoIds: Set<Long>, onClose: () -> Unit) -> Unit

/** 격자와 전체 화면이 사진을 정리하려고 여는 판. 다른 feature 의 것이라 `app` 이 넣어 준다. */
class PhotoSheets(
    val pickAlbum: AlbumPicker,
    val editTags: TagEditor,
)
