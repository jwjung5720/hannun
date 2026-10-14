package app.hannun.core.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/** One reading of the clock: the instant and the device-local calendar day of that same instant. */
data class TimeStamp(
    val now: Instant,
    val today: LocalDate,
)

/**
 * The only way domain code asks "what day is it?" (ADR-04).
 *
 * Review dates are local calendar days of the device zone (PRD 7), so the day is derived from the
 * injected [Clock]; the zone is read on each call because travellers change time zones mid-trip.
 *
 * Prefer [stamp] when both the instant and the day are needed: separate [today] and [now] calls can
 * straddle local midnight and disagree about which day it is.
 */
class CurrentTime(
    private val clock: Clock,
) {
    fun today(): LocalDate = LocalDate.now(clock)

    fun now(): Instant = clock.instant()

    fun stamp(): TimeStamp {
        val instant = clock.instant()
        return TimeStamp(now = instant, today = LocalDate.ofInstant(instant, clock.zone))
    }
}
