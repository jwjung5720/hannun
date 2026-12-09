package app.hannun.core.testing

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class FakeClockTest {
    @Test
    fun `starts at the given instant and zone`() {
        val clock = FakeClock(Instant.parse("2026-10-14T00:00:00Z"), ZoneId.of("Asia/Seoul"))

        clock.instant() shouldBe Instant.parse("2026-10-14T00:00:00Z")
        clock.zone shouldBe ZoneId.of("Asia/Seoul")
    }

    @Test
    fun `advance moves time forward without touching the zone`() {
        val clock = FakeClock(Instant.parse("2026-10-14T00:00:00Z"), ZoneId.of("Asia/Seoul"))

        clock.advance(Duration.ofHours(25))

        clock.instant() shouldBe Instant.parse("2026-10-15T01:00:00Z")
    }

    @Test
    fun `the same instant is a different local date in another zone`() {
        val instant = Instant.parse("2026-10-14T14:30:00Z")

        LocalDate.now(FakeClock(instant, ZoneId.of("Asia/Seoul"))) shouldBe LocalDate.parse("2026-10-14")
        LocalDate.now(FakeClock(instant, ZoneId.of("Asia/Seoul")).withZone(ZoneId.of("America/Los_Angeles"))) shouldBe
            LocalDate.parse("2026-10-14")
        LocalDate.now(FakeClock(Instant.parse("2026-10-14T15:30:00Z"), ZoneId.of("Asia/Seoul"))) shouldBe
            LocalDate.parse("2026-10-15")
    }

    @Test
    fun `time can be set backwards to simulate the user changing the device clock`() {
        val clock = FakeClock(Instant.parse("2026-10-14T00:00:00Z"), ZoneId.of("UTC"))

        clock.set(Instant.parse("2026-10-01T00:00:00Z"))

        clock.instant() shouldBe Instant.parse("2026-10-01T00:00:00Z")
    }

    @Test
    fun `changing the zone keeps the instant`() {
        val clock = FakeClock(Instant.parse("2026-10-14T14:30:00Z"), ZoneId.of("Asia/Seoul"))

        clock.setZone(ZoneId.of("America/Los_Angeles"))

        clock.instant() shouldBe Instant.parse("2026-10-14T14:30:00Z")
        LocalDate.now(clock) shouldBe LocalDate.parse("2026-10-14")
    }
}
