package com.zerokoo.gallery.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.zerokoo.gallery.data.repository.FavoritesRepository
import com.zerokoo.gallery.data.repository.PhotoRepository
import com.zerokoo.gallery.data.repository.TrashRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/** 더보기 판에 적는 장수. 판이 열려 있는 동안만 센다. */
@HiltViewModel
class MoreViewModel
    @Inject
    constructor(
        photos: PhotoRepository,
        favorites: FavoritesRepository,
        trash: TrashRepository,
    ) : ViewModel() {
        /** 아직 세지 못한 것은 들어 있지 않다. 즐겨찾기는 그 화면에 나오는 것만 센다. */
        val counts: StateFlow<Map<MoreItem, Int>> =
            combine(photos.photosByMonthFlow(), favorites.favoriteIdsFlow(), trash.photosFlow()) { all, ids, trashed ->
                mapOf(
                    MoreItem.Favorites to all.months.sumOf { (_, photos) -> photos.count { it.mediaStoreId in ids } },
                    MoreItem.Trash to trashed.photos.months.sumOf { (_, photos) -> photos.size },
                )
            }.flowOn(Dispatchers.Default)
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), emptyMap())
    }
