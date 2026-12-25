package com.zerokoo.gallery.core.common

import io.kotest.matchers.longs.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class TimeProviderTest {
    @Test
    fun `default provider reports current time monotonically`() {
        val a = DefaultTimeProvider.nowUtcMillis()
        Thread.sleep(2)
        val b = DefaultTimeProvider.nowUtcMillis()
        b shouldBeGreaterThan a
    }

    @Test
    fun `fixed provider always returns same instant`() {
        val instant = Instant.parse("2026-06-04T12:00:00Z")
        val fixed: TimeProvider = FixedTimeProvider(Clock.fixed(instant, ZoneOffset.UTC))
        fixed.nowUtcMillis() shouldBe instant.toEpochMilli()
        fixed.nowUtcMillis() shouldBe instant.toEpochMilli()
    }
}
