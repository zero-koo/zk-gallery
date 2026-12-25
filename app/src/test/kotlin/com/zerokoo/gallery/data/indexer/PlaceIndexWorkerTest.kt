package com.zerokoo.gallery.data.indexer

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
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
class PlaceIndexWorkerTest {
    private val places = mockk<PlaceIndexer>()

    @Test fun `저장하지 못하면 세 번 더 하고 그만둔다`() =
        runBlocking<Unit> {
            coEvery { places.readUnread() } throws IOException("저장 공간이 없다")
            (0..3).map { worker(attempt = it).doWork() } shouldBe
                listOf(Result.retry(), Result.retry(), Result.retry(), Result.failure())
        }

    @Test fun `멈추라고 하면 실패로 치지 않는다`() =
        runBlocking<Unit> {
            coEvery { places.readUnread() } throws CancellationException("stopped")
            shouldThrow<CancellationException> { worker(attempt = PlaceIndexWorker.MAX_ATTEMPTS).doWork() }
        }

    private fun worker(attempt: Int): PlaceIndexWorker =
        TestListenableWorkerBuilder<PlaceIndexWorker>(ApplicationProvider.getApplicationContext())
            .setRunAttemptCount(attempt)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        context: Context,
                        name: String,
                        params: WorkerParameters,
                    ): ListenableWorker = PlaceIndexWorker(context, params, places)
                },
            ).build()
}
