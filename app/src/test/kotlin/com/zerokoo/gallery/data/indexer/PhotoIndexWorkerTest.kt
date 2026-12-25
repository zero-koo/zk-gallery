package com.zerokoo.gallery.data.indexer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.BackoffPolicy
import androidx.work.ListenableWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.shouldBe
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.io.IOException

@RunWith(AndroidJUnit4::class)
class PhotoIndexWorkerTest {
    private val indexer = mockk<PhotoIndexer>()

    @Test
    fun `cancellation is neither a failure nor a retry`() =
        runBlocking<Unit> {
            coEvery { indexer.populateFirstIndex() } throws CancellationException("stopped")

            shouldThrow<CancellationException> { worker(attempt = 0).doWork() }
            shouldThrow<CancellationException> { worker(attempt = PhotoIndexWorker.MAX_ATTEMPTS).doWork() }
        }

    @Test
    fun `an error is retried three times and then fails`() =
        runBlocking<Unit> {
            coEvery { indexer.populateFirstIndex() } throws IOException("MediaStore did not answer")

            (0..3).map { worker(attempt = it).doWork() } shouldBe
                listOf(Result.retry(), Result.retry(), Result.retry(), Result.failure())
        }

    @Test
    @Suppress("RestrictedApi") // 요청에 적힌 값을 읽는 공개된 길이 없다.
    fun `request uses exponential backoff with 30 second initial delay`() {
        val request = PhotoIndexWorker.request()
        request.workSpec.backoffPolicy shouldBe BackoffPolicy.EXPONENTIAL
        request.workSpec.backoffDelayDuration shouldBe 30_000L
    }

    @Test
    fun `unique name is the documented constant`() {
        PhotoIndexWorker.UNIQUE_NAME shouldBe "photo_index_initial_population"
    }

    private fun worker(attempt: Int): PhotoIndexWorker =
        TestListenableWorkerBuilder<PhotoIndexWorker>(ApplicationProvider.getApplicationContext())
            .setRunAttemptCount(attempt)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        context: Context,
                        name: String,
                        params: WorkerParameters,
                    ): ListenableWorker = PhotoIndexWorker(context, params, indexer)
                },
            ).build()
}
