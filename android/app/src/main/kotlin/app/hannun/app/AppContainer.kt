package app.hannun.app

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.port.AppDispatchers
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import java.time.Clock

/**
 * Composition root: the single place where adapters are chosen for the domain ports.
 *
 * Plain constructor injection keeps the wiring explicit and compile-time checked without annotation
 * processing. Every port has a default production adapter and can be replaced from tests.
 */
class AppContainer(
    val clock: Clock = DeviceClock(),
    val idGenerator: IdGenerator = UuidIdGenerator(),
    val dispatchers: AppDispatchers = DefaultAppDispatchers(),
    val logger: Logger = NoopLogger,
) {
    val currentTime: CurrentTime = CurrentTime(clock)
}
