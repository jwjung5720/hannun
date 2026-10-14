package app.hannun.core.domain

import java.time.Clock
import java.time.Instant
import java.time.LocalDate

/**
 * The only way domain code asks "what day is it?" (ADR-04).
 *
 * Review dates are local calendar days of the device zone (PRD 7), so [today] is derived from the
 * injected [Clock]; the zone is read on each call because travellers change time zones mid-trip.
 */
class CurrentTime(
    private val clock: Clock,
) {
    fun today(): LocalDate = LocalDate.now(clock)

    fun now(): Instant = clock.instant()
}
