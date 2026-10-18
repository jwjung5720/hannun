package app.hannun.app

import app.hannun.core.domain.CurrentTime
import app.hannun.core.testing.FakeClock
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DebugClockTest {
    @Test
    fun `E2E-10 debug date offset leaves the device clock unchanged and can be reset`() {
        val device = FakeClock(Instant.parse("2026-10-18T00:00:00Z"))
        val debug = DebugClock(device)
        debug.setDayOffset(1)
        CurrentTime(debug).today() shouldBe LocalDate.parse("2026-10-19")
        device.instant() shouldBe Instant.parse("2026-10-18T00:00:00Z")
        debug.setDayOffset(0)
        debug.instant() shouldBe device.instant()
    }

    @Test
    fun `debug clock follows live device zone changes and withZone keeps the same instant`() {
        val device = FakeClock(Instant.parse("2026-10-18T00:00:00Z"))
        val debug = DebugClock(device)
        debug.setDayOffset(2)
        device.setZone(ZoneId.of("America/Los_Angeles"))
        debug.zone shouldBe device.zone
        debug.withZone(ZoneId.of("Asia/Tokyo")).instant() shouldBe debug.instant()
    }
}
