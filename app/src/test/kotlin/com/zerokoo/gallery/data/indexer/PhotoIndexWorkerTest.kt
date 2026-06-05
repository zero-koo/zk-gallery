package com.zerokoo.gallery.data.indexer

import androidx.work.BackoffPolicy
import io.kotest.matchers.shouldBe
import org.junit.Test

class PhotoIndexWorkerTest {

    @Test
    fun `request is expedited`() {
        val request = PhotoIndexWorker.request()
        request.workSpec.expedited shouldBe true
    }

    @Test
    fun `request uses exponential backoff with 30 second initial delay`() {
        val request = PhotoIndexWorker.request()
        request.workSpec.backoffPolicy shouldBe BackoffPolicy.EXPONENTIAL
        request.workSpec.backoffDelayDuration shouldBe 30_000L
    }

    @Test
    fun `unique name is the documented constant`() {
        PhotoIndexWorker.UNIQUE_NAME shouldBe "photo_index_initial_population"
    }

    @Test
    fun `MAX_ATTEMPTS is 3`() {
        PhotoIndexWorker.MAX_ATTEMPTS shouldBe 3
    }
}
