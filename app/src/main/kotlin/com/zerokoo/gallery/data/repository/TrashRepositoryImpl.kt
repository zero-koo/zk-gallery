package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.Photo
import kotlinx.coroutines.flow.Flow

class TrashRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val mutations: AndroidPhotoMutations?,
    private val pagingConfig: PagingConfig = PagingConfig(pageSize = 60),
) : TrashRepository {

    override fun trashedPagingFlow(): Flow<PagingData<Photo>> =
        Pager(pagingConfig) { source.pagingSourceTrashed() }.flow

    override suspend fun buildRestoreRequest(ids: List<Long>): IntentSender =
        requireMutations().buildRestoreRequest(ids)

    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender =
        requireMutations().buildDeletePermanentlyRequest(ids)

    override suspend fun buildEmptyTrashRequests(): List<IntentSender> =
        source.queryTrashedIds().chunked(MAX_URIS_PER_REQUEST).map { requireMutations().buildDeletePermanentlyRequest(it) }

    private fun requireMutations(): AndroidPhotoMutations = mutations
        ?: throw UnsupportedOperationException("Unit tests use mutations=null; instrumented tests provide it")

    private companion object {
        /** targetSdk 36 부터 MediaStore 가 이보다 많은 사진을 한 번에 받지 않는다. */
        const val MAX_URIS_PER_REQUEST = 2_000
    }
}
