package com.zerokoo.gallery.data.repository

import android.content.IntentSender
import com.zerokoo.gallery.core.common.TimeProvider
import com.zerokoo.gallery.data.mediastore.MediaStorePhotoSource
import com.zerokoo.gallery.data.model.TrashedPhoto
import com.zerokoo.gallery.data.model.TrashedPhotos
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.mapLatest
import java.io.IOException
import java.time.ZoneId

class TrashRepositoryImpl(
    private val source: MediaStorePhotoSource,
    private val time: TimeProvider,
    private val zones: Flow<ZoneId>,
    private val mutations: AndroidPhotoMutations?,
) : TrashRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun photosFlow(): Flow<TrashedPhotos> =
        combine(source.revision.mapLatest { readTrash() }, zones) { trashed, zone ->
            TrashedPhotos(
                photos = trashed.map { it.photo }.byMonth(zone, time.nowUtcMillis()),
                expiresUtc = buildMap { trashed.forEach { (photo, expires) -> if (expires != null) put(photo.mediaStoreId, expires) } },
            )
        }
            .distinctUntilChanged()
            .flowOn(Dispatchers.Default)

    /** MediaStore 의 프로세스가 도중에 죽으면 답이 없다. 다시 뜰 때까지 되풀이한다. */
    private suspend fun readTrash(): List<TrashedPhoto> {
        while (true) {
            source.queryTrashed()?.let { return it }
            delay(1_000L)
        }
    }

    override suspend fun stillTrashed(ids: Collection<Long>): Set<Long> {
        val trashed = source.queryTrashed() ?: throw IOException("MediaStore did not return every trashed photo")
        return trashed.mapTo(HashSet()) { it.photo.mediaStoreId }.apply { retainAll(ids.toSet()) }
    }

    override suspend fun deletedAmong(ids: Collection<Long>): Set<Long> = source.queryDeletedIds(ids).orEmpty()

    override suspend fun buildRestoreRequest(ids: List<Long>): IntentSender = requireMutations().buildRestoreRequest(ids)

    override suspend fun buildDeletePermanentlyRequest(ids: List<Long>): IntentSender = requireMutations().buildDeletePermanentlyRequest(ids)

    private fun requireMutations(): AndroidPhotoMutations = mutations
        ?: throw UnsupportedOperationException("Unit tests use mutations=null; instrumented tests provide it")
}
