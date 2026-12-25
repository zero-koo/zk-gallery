package com.zerokoo.gallery.support

import com.zerokoo.gallery.data.model.TrashedPhotos
import com.zerokoo.gallery.data.repository.TrashRepository
import kotlinx.coroutines.flow.Flow

/** 휴지통을 쓰지 않는 화면의 테스트에 준다. */
object NoTrash : TrashRepository {
    override fun photosFlow(): Flow<TrashedPhotos> = error("not used")

    override suspend fun stillTrashed(ids: Collection<Long>) = error("not used")

    override suspend fun deletedAmong(ids: Collection<Long>) = error("not used")

    override suspend fun buildRestoreRequest(ids: List<Long>) = error("not used")

    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>) = error("not used")
}
