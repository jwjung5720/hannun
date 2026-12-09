package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.port.AnalyticsTracker
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Optional telemetry must never delay or fail the user's operation. */
fun CoroutineScope.reportAnalytics(
    tracker: AnalyticsTracker?,
    event: AnalyticsEvent,
) {
    if (tracker == null) return
    launch {
        try {
            tracker.track(event)
        } catch (
            cancelled: CancellationException,
        ) {
            throw cancelled
        } catch (_: Exception) {
            // Optional provider failure.
        }
    }
}

fun Session.startedAnalytics(locale: AppLanguage) =
    AnalyticsEvent(
        "session_started",
        locale,
        mapOf(
            "session_id" to id.value,
            "mode" to mode.name,
            "category" to
                when (val selected = filter) {
                    CategoryFilter.All -> "ALL"
                    is CategoryFilter.Only -> selected.category.name
                },
            "planned_count" to (orderedCardIds.size - skippedCardIds.size).toString(),
        ),
    )

fun Session.completedAnalytics(
    locale: AppLanguage,
    count: Int,
) = AnalyticsEvent(
    "session_completed",
    locale,
    mapOf(
        "session_id" to id.value,
        "valid_count" to count.toString(),
        "duration_ms" to
            java.time.Duration
                .between(startedAt, requireNotNull(completedAt))
                .toMillis()
                .coerceAtLeast(0)
                .toString(),
    ),
)
