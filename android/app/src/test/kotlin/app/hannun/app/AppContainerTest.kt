package app.hannun.app

import app.hannun.core.domain.port.AppDispatchers
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import app.hannun.core.testing.FakeClock
import app.hannun.core.testing.RecordingLogger
import app.hannun.core.testing.SequentialIdGenerator
import app.hannun.core.testing.TestAppDispatchers
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.test.StandardTestDispatcher
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class AppContainerTest {
    @Test
    fun `defaults wire the production adapters to the ports`() {
        val container = AppContainer()

        (container.idGenerator is UuidIdGenerator) shouldBe true
        (container.dispatchers is DefaultAppDispatchers) shouldBe true
        container.logger shouldBe NoopLogger
    }

    @Test
    fun `default clock is the live device clock not a zone snapshot`() {
        val container = AppContainer()

        (container.clock is DeviceClock) shouldBe true
    }

    @Test
    fun `current time is built from the injected clock so tests control the day`() {
        val clock = FakeClock(Instant.parse("2026-10-14T15:00:00Z"), ZoneId.of("Asia/Seoul"))

        val container = AppContainer(clock = clock)

        container.currentTime.today() shouldBe LocalDate.parse("2026-10-15")
    }

    @Test
    fun `every port can be replaced without touching the container`() {
        val ids: IdGenerator = SequentialIdGenerator("event")
        val dispatchers: AppDispatchers = TestAppDispatchers(StandardTestDispatcher())
        val logger: Logger = RecordingLogger()

        val container = AppContainer(idGenerator = ids, dispatchers = dispatchers, logger = logger)

        container.idGenerator shouldBe ids
        container.dispatchers shouldBe dispatchers
        container.logger shouldBe logger
    }

    @Test
    fun `default dispatchers are distinct threading policies`() {
        val dispatchers = DefaultAppDispatchers()

        (dispatchers.io === dispatchers.default) shouldBe false
    }
}
