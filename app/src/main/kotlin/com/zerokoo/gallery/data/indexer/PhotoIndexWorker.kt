package com.zerokoo.gallery.data.indexer

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

@HiltWorker
class PhotoIndexWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val indexer: PhotoIndexer,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result =
            try {
                indexer.populateFirstIndex()
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                // 무엇 때문이든 몇 번 더 해 본다.
                if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
            }

        companion object {
            const val UNIQUE_NAME = "photo_index_initial_population"
            const val MAX_ATTEMPTS = 3
            private const val BACKOFF_SECONDS = 30L

            fun request() =
                OneTimeWorkRequestBuilder<PhotoIndexWorker>()
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                    .build()
        }
    }
