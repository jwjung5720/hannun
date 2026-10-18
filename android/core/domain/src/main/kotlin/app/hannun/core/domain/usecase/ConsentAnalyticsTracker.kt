package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.port.AnalyticsQueue
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.SettingsRepository
import app.hannun.core.domain.rules.AnalyticsPolicy
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One process-wide gate serializes tracking and preference changes; collection fails closed. */
class ConsentAnalyticsTracker(
    private val settings: SettingsRepository,
    private val queue: AnalyticsQueue,
) : AnalyticsTracker {
    private val mutex = Mutex()
    private var blocked = false

    override suspend fun track(event: AnalyticsEvent) {
        try {
            mutex.withLock {
                val snapshot = event.copy(properties = event.properties.toMap())
                if (!blocked && settings.values.first().analyticsConsent && AnalyticsPolicy.accepts(snapshot)) queue.enqueue(snapshot)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            // Optional analytics cannot interrupt learning when preferences or the queue fail.
        }
    }

    override suspend fun setConsent(enabled: Boolean) {
        mutex.withLock {
            if (enabled) {
                if (blocked) queue.clear()
                settings.update { it.copy(analyticsConsent = true) }
                blocked = false
            } else {
                blocked = true
                try {
                    queue.clear()
                } finally {
                    settings.update { it.copy(analyticsConsent = false) }
                }
            }
        }
    }
}
