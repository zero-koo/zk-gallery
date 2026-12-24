package com.zerokoo.gallery.data.repository

import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import kotlinx.coroutines.flow.Flow

class IndexRepositoryImpl(
    private val indexer: PhotoIndexer,
    private val workManager: () -> WorkManager,
) : IndexRepository {

    override val firstIndexPercent: Flow<Int?> = indexer.firstIndexPercent

    override suspend fun startFirstIndex() {
        if (indexer.hasFirstIndex()) return
        workManager().enqueueUniqueWork(PhotoIndexWorker.UNIQUE_NAME, ExistingWorkPolicy.KEEP, PhotoIndexWorker.request())
    }
}
