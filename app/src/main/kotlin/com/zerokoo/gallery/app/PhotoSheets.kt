package com.zerokoo.gallery.app

import com.zerokoo.gallery.core.ui.PhotoSheets
import com.zerokoo.gallery.feature.albums.AddToAlbumSheet
import com.zerokoo.gallery.feature.albums.EditTagsSheet

internal val photoSheets =
    PhotoSheets(
        pickAlbum = { photoIds, onClose -> AddToAlbumSheet(photoIds, onClose) },
        editTags = { photoIds, onClose -> EditTagsSheet(photoIds, onClose) },
    )
