package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AnalyticsEvent

object AnalyticsPolicy {
    private val fields =
        mapOf(
            "onboarding_completed" to setOf("elapsed_ms", "app_version"),
            "session_started" to setOf("session_id", "mode", "category", "planned_count"),
            "card_rated" to setOf("event_id", "session_id", "card_id", "direction", "input"),
            "answer_strip_action" to setOf("session_id", "card_id", "action"),
            "audio_played" to setOf("session_id", "card_id", "source"),
            "card_tapped_hint" to setOf("session_id", "card_id"),
            "rating_undone" to setOf("event_id", "session_id"),
            "session_completed" to setOf("session_id", "valid_count", "duration_ms"),
            "content_error" to setOf("pack_version", "error_code"),
        )

    fun accepts(event: AnalyticsEvent): Boolean =
        fields[event.name] == event.properties.keys &&
            event.properties.all { (key, value) ->
                when (key) {
                    "input" -> value in setOf("swipe", "button", "key")
                    "direction" -> value in setOf("AGAIN", "GOT_IT")
                    "action" -> value in setOf("listen", "phrase")
                    "source" -> value in setOf("card", "strip")
                    "elapsed_ms", "duration_ms", "planned_count", "valid_count" ->
                        value.toLongOrNull()?.let { it in 0..1_000_000_000_000L } ==
                            true
                    "mode" ->
                        app.hannun.core.domain.model.SessionMode.entries
                            .any { it.name == value }
                    "category" -> value.matches(Regex("[A-Z_]{1,30}"))
                    "error_code" -> value in setOf("CONTENT", "NETWORK", "STORAGE", "UNAVAILABLE", "APP_UPDATE_REQUIRED")
                    else -> value.matches(Regex("[A-Za-z0-9._:-]{1,100}"))
                }
            }
}
