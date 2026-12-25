package com.zerokoo.gallery.data.repository

import android.database.SQLException
import androidx.work.ExistingWorkPolicy
import androidx.work.WorkManager
import com.zerokoo.gallery.data.indexer.PhotoIndexWorker
import com.zerokoo.gallery.data.indexer.PhotoIndexer
import com.zerokoo.gallery.data.indexer.PlaceIndexer
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException

class IndexRepositoryImpl(
    private val indexer: PhotoIndexer,
    private val places: PlaceIndexer,
    private val workManager: () -> WorkManager,
) : IndexRepository {
    override val firstIndexPercent: Flow<Int?> = indexer.firstIndexPercent

    override suspend fun startFirstIndex() {
        if (indexer.hasFirstIndex()) return
        workManager().enqueueUniqueWork(PhotoIndexWorker.UNIQUE_NAME, ExistingWorkPolicy.KEEP, PhotoIndexWorker.request())
    }

    override val rebuildPercent: Flow<Int?> = indexer.rebuildPercent

    override suspend fun rebuild(): Boolean =
        withContext(NonCancellable) {
            try {
                indexer.populateIndex()
                places.readAllAgain()
                true
            } catch (_: IOException) {
                false
            } catch (_: SQLException) {
                false
            }
        }
}
