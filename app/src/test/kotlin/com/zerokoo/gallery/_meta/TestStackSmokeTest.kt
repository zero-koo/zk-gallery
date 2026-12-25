package com.zerokoo.gallery._meta

import android.os.Build
import app.cash.turbine.test
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private interface Greeter {
    fun greet(name: String): String
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.UPSIDE_DOWN_CAKE]) // API 34 — modern but stable on Robolectric
class TestStackSmokeTest {
    @Test
    fun robolectric_provides_Build_VERSION() {
        // Robolectric provides Android SDK at compile + run time.
        Build.VERSION.SDK_INT shouldBe Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }

    @Test
    fun mockk_can_mock_interfaces() {
        val greeter = mockk<Greeter>()
        every { greeter.greet("world") } returns "hello, world"
        greeter.greet("world") shouldBe "hello, world"
    }

    @Test
    fun coroutines_test_and_turbine_observe_flows() =
        runTest {
            val flow = MutableStateFlow(0)
            flow.test {
                awaitItem() shouldBe 0
                flow.value = 1
                awaitItem() shouldBe 1
                flow.value = 42
                awaitItem() shouldBe 42
                cancelAndIgnoreRemainingEvents()
            }
        }
}
