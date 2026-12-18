package com.sfary.namaa.core

import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/** Injectable time source so tests can fix "now". */
class TimeProvider(var clock: Clock = Clock.systemDefaultZone()) {
    fun nowMillis(): Long = clock.millis()
    fun today(): LocalDate = LocalDate.now(clock)
    fun now(): LocalDateTime = LocalDateTime.now(clock)
}
