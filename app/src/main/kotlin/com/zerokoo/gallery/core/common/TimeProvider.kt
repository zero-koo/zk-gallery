package com.zerokoo.gallery.core.common

import java.time.Clock
import java.time.Instant

interface TimeProvider {
    fun nowUtcMillis(): Long

    fun nowInstant(): Instant
}

object DefaultTimeProvider : TimeProvider {
    private val clock: Clock = Clock.systemUTC()

    override fun nowUtcMillis(): Long = clock.millis()

    override fun nowInstant(): Instant = clock.instant()
}

class FixedTimeProvider(
    private val clock: Clock,
) : TimeProvider {
    override fun nowUtcMillis(): Long = clock.millis()

    override fun nowInstant(): Instant = clock.instant()
}
