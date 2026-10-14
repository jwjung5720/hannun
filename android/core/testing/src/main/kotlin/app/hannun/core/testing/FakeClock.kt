package app.hannun.core.testing

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Mutable [Clock] for tests: move time forward or backward and change the device zone. */
class FakeClock(
    initial: Instant = Instant.parse("2026-10-14T00:00:00Z"),
    initialZone: ZoneId = ZoneId.of("Asia/Seoul"),
) : Clock() {
    private var current: Instant = initial
    private var zone: ZoneId = initialZone

    override fun getZone(): ZoneId = zone

    override fun withZone(zone: ZoneId): Clock = FakeClock(current, zone)

    override fun instant(): Instant = current

    fun advance(duration: Duration) {
        current = current.plus(duration)
    }

    fun set(instant: Instant) {
        current = instant
    }

    fun setZone(newZone: ZoneId) {
        zone = newZone
    }
}
