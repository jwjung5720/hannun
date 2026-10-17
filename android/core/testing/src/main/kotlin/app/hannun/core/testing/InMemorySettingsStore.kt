package app.hannun.core.testing

import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.port.SettingsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemorySettingsStore(
    initial: AppSettings = AppSettings(),
) : SettingsRepository {
    private val state = MutableStateFlow(initial)
    override val values: StateFlow<AppSettings> = state
    var failWrites: Boolean = false
    private val mutex = Mutex()

    override suspend fun update(transform: (AppSettings) -> AppSettings) =
        mutex.withLock {
            check(!failWrites) { "injected settings failure" }
            state.value = transform(state.value)
        }
}
