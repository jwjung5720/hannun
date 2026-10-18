package app.hannun.app

import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicLong

/** Debug-only offset; the device clock and operating system settings are never changed. */
internal class DebugClock(
    private val device: Clock,
    initialDays: Long = 0,
) : Clock() {
    private val days = AtomicLong(initialDays)

    fun setDayOffset(value: Long) {
        days.set(value)
    }

    override fun instant(): Instant = device.instant().plus(Duration.ofDays(days.get()))

    override fun getZone(): ZoneId = device.zone

    override fun withZone(zone: ZoneId): Clock = DebugClock(device.withZone(zone), days.get())
}
