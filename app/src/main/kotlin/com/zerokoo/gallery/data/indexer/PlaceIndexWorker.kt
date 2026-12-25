package com.zerokoo.gallery.data.indexer

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.BackoffPolicy
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

/** [PhotoIndexWorker] 와 같은 규칙으로 돈다. 제약을 두지 않아, 켜자마자 배터리가 모자라도 지도가 비어 있지 않다. */
@HiltWorker
class PlaceIndexWorker
    @AssistedInject
    constructor(
        @Assisted appContext: Context,
        @Assisted params: WorkerParameters,
        private val places: PlaceIndexer,
    ) : CoroutineWorker(appContext, params) {
        override suspend fun doWork(): Result =
            try {
                places.readUnread()
                Result.success()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
            }

        companion object {
            private const val UNIQUE_NAME = "photo_places"
            const val MAX_ATTEMPTS = 3
            private const val BACKOFF_SECONDS = 30L

            /** 앞의 것이 실패해 기다리는 중이어도 [anew] 면 바로 시작한다. */
            fun start(
                workManager: WorkManager,
                anew: Boolean,
            ) {
                val request =
                    OneTimeWorkRequestBuilder<PlaceIndexWorker>()
                        .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                        .build()
                workManager.enqueueUniqueWork(UNIQUE_NAME, if (anew) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
            }
        }
    }
