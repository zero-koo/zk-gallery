package com.zerokoo.gallery.support

import androidx.compose.runtime.LaunchedEffect
import io.kotest.matchers.collections.shouldContainExactly
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ScreenRuleTest {

    @get:Rule val compose = screenRule()

    @Test
    fun `a state changed on another thread reaches the screen on the main thread`() {
        val state = MutableStateFlow(0)
        val receivedOn = CopyOnWriteArrayList<Thread>()
        compose.setContent { LaunchedEffect(Unit) { state.collect { receivedOn += Thread.currentThread() } } }
        compose.waitForIdle()

        thread { state.value = 1 }.join()
        compose.waitForIdle()

        val main = compose.activity.mainLooper.thread
        receivedOn.shouldContainExactly(main, main)
    }
}
