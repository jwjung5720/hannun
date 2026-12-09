package app.hannun.core.testing

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/**
 * Mutable [Clock] for tests: move time forward or backward and change the device zone.
 *
 * Reads and writes are synchronized so tests that touch the clock from several threads stay deterministic.
 * [withZone] returns an independent snapshot, matching the `java.time.Clock` contract.
 */
class FakeClock(
    initial: Instant = Instant.parse("2026-10-14T00:00:00Z"),
    initialZone: ZoneId = ZoneId.of("Asia/Seoul"),
) : Clock() {
    private val lock = Any()
    private var current: Instant = initial
    private var zone: ZoneId = initialZone

    override fun getZone(): ZoneId = synchronized(lock) { zone }

    override fun withZone(zone: ZoneId): Clock = synchronized(lock) { FakeClock(current, zone) }

    override fun instant(): Instant = synchronized(lock) { current }

    fun advance(duration: Duration) {
        synchronized(lock) { current = current.plus(duration) }
    }

    fun set(instant: Instant) {
        synchronized(lock) { current = instant }
    }

    fun setZone(newZone: ZoneId) {
        synchronized(lock) { zone = newZone }
    }
}
