package com.zerokoo.gallery.core.common

import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Test

class LongEnoughToTellTest {
    private fun indexingFor(millis: Long) =
        flow {
            emit(null)
            emit(0)
            delay(millis)
            emit(null)
        }

    @Test fun `0_5초 안에 끝난 색인은 알리지 않는다`() =
        runTest {
            longEnoughToTell(indexingFor(499L)).toList() shouldBe listOf(null)
        }

    @Test fun `더 걸리는 색인은 그때의 진행률부터 알린다`() =
        runTest {
            val percent = MutableStateFlow<Int?>(0)
            longEnoughToTell(percent).test {
                awaitItem() shouldBe null
                delay(400L)
                percent.value = 30
                awaitItem() shouldBe 30
                percent.value = 60
                awaitItem() shouldBe 60
                percent.value = null
                awaitItem() shouldBe null
            }
        }
}
