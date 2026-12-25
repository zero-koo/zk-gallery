package com.zerokoo.gallery.data.repository

import com.zerokoo.gallery.data.indexer.PlaceIndexer
import com.zerokoo.gallery.data.model.MapArea
import com.zerokoo.gallery.data.model.PlacedPhoto
import com.zerokoo.gallery.data.room.dao.PhotoPlaceDao
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class PlaceRepositoryImpl(
    private val indexer: PlaceIndexer,
    private val dao: PhotoPlaceDao,
) : PlaceRepository {

    override val isOn: Flow<Boolean> = indexer.isOn

    override val percent: Flow<Int?> = indexer.percent

    override fun isPermitted(): Boolean = indexer.isPermitted()

    override suspend fun turnOn(): Boolean = indexer.turnOn()

    override suspend fun turnOff() = withContext(NonCancellable) { indexer.turnOff() }

    override fun photosIn(area: MapArea): Flow<List<PlacedPhoto>> = dao.photosIn(area.south, area.west, area.north, area.east)
}
