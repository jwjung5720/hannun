package app.hannun.core.domain.model

/** Machine output, never a reviewed content-card definition. */
data class SignTranslation(
    val source: String,
    val text: String,
    val language: AppLanguage,
)

class TranslationModelRequired : Exception()
