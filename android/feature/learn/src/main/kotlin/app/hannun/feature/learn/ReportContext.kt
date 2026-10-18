package app.hannun.feature.learn

data class ReportContext(
    val appVersion: String? = null,
    val packVersion: String? = null,
    val language: String? = null,
    val supportEmail: String? = null,
)

enum class ReportIssue { MEANING, KOREAN_TEXT, AUDIO, PHOTO, OTHER }
