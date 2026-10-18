package app.hannun.core.domain.port

import app.hannun.core.domain.model.AnalyticsEvent

interface AnalyticsTracker {
    suspend fun track(event: AnalyticsEvent)

    suspend fun setConsent(enabled: Boolean)
}

interface AnalyticsQueue {
    suspend fun enqueue(event: AnalyticsEvent)

    suspend fun clear()
}

/** No analytics provider is configured. Even consented events are discarded in this version. */
object NoopAnalyticsQueue : AnalyticsQueue {
    override suspend fun enqueue(event: AnalyticsEvent) = Unit

    override suspend fun clear() = Unit
}
