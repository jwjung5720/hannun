package app.hannun.core.domain.port

import app.hannun.core.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val values: Flow<AppSettings>

    /** Transforms the latest committed preferences atomically. Failure leaves them unchanged. */
    suspend fun update(transform: (AppSettings) -> AppSettings)
}
