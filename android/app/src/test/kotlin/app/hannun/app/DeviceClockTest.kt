package app.hannun.app

import app.hannun.core.domain.CurrentTime
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class DeviceClockTest {
    private val original: TimeZone = TimeZone.getDefault()

    @AfterEach
    fun restoreZone() {
        TimeZone.setDefault(original)
    }

    @Test
    fun `zone follows the device zone when it changes while the app is running`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        val clock = DeviceClock()
        clock.zone shouldBe ZoneId.of("Asia/Seoul")

        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        clock.zone shouldBe ZoneId.of("America/Los_Angeles")
    }

    @Test
    fun `review day changes with the traveller zone without recreating the clock`() {
        val fixed = Instant.parse("2026-10-14T20:00:00Z")
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Seoul"))
        val clock = DeviceClock()

        LocalDate.ofInstant(fixed, clock.zone) shouldBe LocalDate.parse("2026-10-15")
        TimeZone.setDefault(TimeZone.getTimeZone("America/Los_Angeles"))

        LocalDate.ofInstant(fixed, clock.zone) shouldBe LocalDate.parse("2026-10-14")
    }

    @Test
    fun `reports a current instant`() {
        val before = Instant.now()

        val reading = DeviceClock().instant()

        (reading >= before) shouldBe true
    }

    @Test
    fun `current time built on it uses the live zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        val time = CurrentTime(DeviceClock())

        TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati"))

        time.stamp().today shouldBe LocalDate.ofInstant(time.stamp().now, ZoneId.of("Pacific/Kiritimati"))
    }

    @Test
    fun `withZone gives a fixed zone clock as the Clock contract requires`() {
        val fixedZone = DeviceClock().withZone(ZoneId.of("Asia/Tokyo"))

        fixedZone.zone shouldBe ZoneId.of("Asia/Tokyo")
    }
}
