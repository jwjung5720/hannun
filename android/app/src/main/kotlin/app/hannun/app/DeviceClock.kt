package app.hannun.app

import java.time.Clock
import java.time.Instant
import java.time.ZoneId

/**
 * Production adapter for time: the system clock with the zone looked up on **every** call.
 *
 * `Clock.systemDefaultZone()` captures the zone once, so a traveller who changes time zone while the
 * app process is alive would keep getting yesterday's or tomorrow's review day. Android updates the
 * JVM default zone when the device zone changes, so reading it per call stays correct.
 */
class DeviceClock : Clock() {
    override fun getZone(): ZoneId = ZoneId.systemDefault()

    override fun withZone(zone: ZoneId): Clock = system(zone)

    override fun instant(): Instant = Instant.now()
}
