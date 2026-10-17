package app.hannun.app

import android.content.Context
import app.hannun.core.data.LearningDatabase
import app.hannun.core.data.RoomLearningStore
import app.hannun.core.data.SettingsStore
import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.port.AppDispatchers
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.time.Clock

/**
 * Composition root: the single place where adapters are chosen for the domain ports.
 *
 * Plain constructor injection keeps the wiring explicit and compile-time checked without annotation
 * processing. Every port has a default production adapter and can be replaced from tests.
 */
class AppContainer(
    private val context: Context? = null,
    val clock: Clock = DeviceClock(),
    val idGenerator: IdGenerator = UuidIdGenerator(),
    val dispatchers: AppDispatchers = DefaultAppDispatchers(),
    val logger: Logger = NoopLogger,
) {
    val currentTime: CurrentTime = CurrentTime(clock)

    // Context is unnecessary for pure JVM adapter tests. Persistence is created lazily for features.
    private val database by lazy { LearningDatabase.open(requireNotNull(context)) }
    private val roomStore by lazy { RoomLearningStore(database, logger) }
    val learningStore: LearningStore get() = roomStore
    val settings: SettingsStore by lazy {
        SettingsStore.open(requireNotNull(context), CoroutineScope(SupervisorJob() + dispatchers.io))
    }

    suspend fun resetProgress() = roomStore.resetProgress()
}
