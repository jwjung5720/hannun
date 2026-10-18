package app.hannun.core.domain.model

data class ReportDraft(
    val recipient: String,
    val subject: String,
    val body: String,
)
