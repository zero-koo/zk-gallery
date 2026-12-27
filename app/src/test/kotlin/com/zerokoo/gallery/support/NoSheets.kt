package com.zerokoo.gallery.support

import com.zerokoo.gallery.core.ui.PhotoSheets

/** 앨범이나 태그를 고르지 않는 테스트의 자리. */
val NoSheets = PhotoSheets(pickAlbum = { _, _ -> }, editTags = { _, _ -> })
