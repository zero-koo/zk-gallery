package com.zerokoo.gallery.core.common

import io.kotest.matchers.shouldBe
import kotlinx.coroutines.Dispatchers
import org.junit.Test

class DispatcherProviderTest {
    @Test
    fun `default provider returns Dispatchers IO main and default`() {
        val provider: DispatcherProvider = DefaultDispatcherProvider
        provider.io shouldBe Dispatchers.IO
        provider.main shouldBe Dispatchers.Main
        provider.default shouldBe Dispatchers.Default
    }
}
