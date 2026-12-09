package app.hannun.core.domain

import app.hannun.core.testing.FakeClock
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class CurrentTimeTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    @Test
    fun `today is the local date of the injected clock`() {
        val clock = FakeClock(Instant.parse("2026-10-14T14:59:59Z"), seoul)

        CurrentTime(clock).today() shouldBe LocalDate.parse("2026-10-14")
    }

    @Test
    fun `today rolls over at local midnight rather than UTC midnight`() {
        val clock = FakeClock(Instant.parse("2026-10-14T15:00:00Z"), seoul)

        CurrentTime(clock).today() shouldBe LocalDate.parse("2026-10-15")
    }

    @Test
    fun `now returns the instant of the injected clock`() {
        val clock = FakeClock(Instant.parse("2026-10-14T01:02:03Z"), seoul)

        CurrentTime(clock).now() shouldBe Instant.parse("2026-10-14T01:02:03Z")
    }

    @Test
    fun `follows the clock when the device zone changes`() {
        val clock = FakeClock(Instant.parse("2026-10-14T20:00:00Z"), seoul)
        val time = CurrentTime(clock)
        time.today() shouldBe LocalDate.parse("2026-10-15")

        clock.setZone(ZoneId.of("America/Los_Angeles"))

        time.today() shouldBe LocalDate.parse("2026-10-14")
    }

    @Test
    fun `stamp reads the clock once so the day always matches the instant`() {
        val clock = FakeClock(Instant.parse("2026-10-14T14:59:59.999Z"), seoul)

        val stamp = CurrentTime(clock).stamp()

        stamp.now shouldBe Instant.parse("2026-10-14T14:59:59.999Z")
        stamp.today shouldBe LocalDate.parse("2026-10-14")
    }

    @Test
    fun `stamp day is the zone local date of its own instant at the midnight boundary`() {
        val clock = FakeClock(Instant.parse("2026-10-14T15:00:00Z"), seoul)

        val stamp = CurrentTime(clock).stamp()

        stamp.today shouldBe LocalDate.ofInstant(stamp.now, seoul)
        stamp.today shouldBe LocalDate.parse("2026-10-15")
    }
}
