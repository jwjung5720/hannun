package app.hannun.core.domain.model

data class AnalyticsEvent(
    val name: String,
    val uiLocale: AppLanguage,
    val properties: Map<String, String> = emptyMap(),
)
