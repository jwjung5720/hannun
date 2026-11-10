package app.hannun.core.domain.port

import app.hannun.core.domain.model.AppLanguage

/** Translates Korean text, with model downloads permitted only by an explicit user action. */
fun interface SignTranslator {
    suspend fun translate(
        text: String,
        language: AppLanguage,
        allowDownload: Boolean,
    ): String
}
