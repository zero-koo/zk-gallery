package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.PhotosByMonth
import com.zerokoo.gallery.data.model.PlaceClusters
import com.zerokoo.gallery.data.model.PlaceKey
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.data.repository.PlaceRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow

class FakePlaces(
    photos: List<PlacedPhoto> = emptyList(),
) : PlaceRepository {
    var permitted = false
    override val isOn = MutableStateFlow(false)
    override val percent = MutableStateFlow<Int?>(null)
    override val clusters = MutableStateFlow(PlaceClusters(photos))

    override fun isPermitted() = permitted

    override suspend fun turnOn() {
        isOn.value = permitted
    }

    override suspend fun turnOff() {
        isOn.value = false
    }

    override fun photosFlow(key: PlaceKey): Flow<PhotosByMonth> = emptyFlow()
}
