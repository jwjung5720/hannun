package app.hannun.app

import app.hannun.core.domain.CurrentTime
import io.kotest.matchers.shouldBe
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
class CurrentTimeApiCompatibilityTest {
    private val fixedInstant = Instant.parse("2026-11-07T00:30:00Z")
    private val seoulClock = Clock.fixed(fixedInstant, ZoneId.of("Asia/Seoul"))
    private val nyClock = Clock.fixed(fixedInstant, ZoneId.of("America/New_York"))

    @Test
    @Config(sdk = [26])
    fun `stamp runs on Android 8_0 API 26 minimum SDK without NoSuchMethodError`() {
        val seoulTime = CurrentTime(seoulClock).stamp()
        seoulTime.now shouldBe fixedInstant
        // UTC 00:30 on Nov 7 is 09:30 on Nov 7 in Seoul (UTC+9)
        seoulTime.today shouldBe LocalDate.of(2026, 11, 7)

        val nyTime = CurrentTime(nyClock).stamp()
        nyTime.now shouldBe fixedInstant
        // UTC 00:30 on Nov 7 is 19:30 on Nov 6 in New York (UTC-5)
        nyTime.today shouldBe LocalDate.of(2026, 11, 6)
    }

    @Test
    @Config(sdk = [32])
    fun `stamp runs on Android 12L API 32 without NoSuchMethodError`() {
        val seoulTime = CurrentTime(seoulClock).stamp()
        seoulTime.now shouldBe fixedInstant
        seoulTime.today shouldBe LocalDate.of(2026, 11, 7)
    }

    @Test
    @Config(sdk = [35])
    fun `stamp runs on Android 15 API 35`() {
        val seoulTime = CurrentTime(seoulClock).stamp()
        seoulTime.now shouldBe fixedInstant
        seoulTime.today shouldBe LocalDate.of(2026, 11, 7)
    }

    @Test
    @Config(sdk = [28])
    fun `stamp runs on Android 9 API 28 without NoSuchMethodError`() {
        val seoulTime = CurrentTime(seoulClock).stamp()
        seoulTime.now shouldBe fixedInstant
        seoulTime.today shouldBe LocalDate.of(2026, 11, 7)
    }
}
