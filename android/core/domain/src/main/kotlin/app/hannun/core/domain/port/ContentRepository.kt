package app.hannun.core.domain.port

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.LocalizedCard

/** Validated, published, non-withdrawn cards only. Drafts are never learner-facing. */
interface ContentRepository {
    suspend fun version(): String

    suspend fun cards(language: AppLanguage): List<LocalizedCard>

    /** Static test adapters can use this default; mutable adapters must override it atomically. */
    suspend fun catalog(
        language: AppLanguage,
        version: String? = null,
    ): ContentCatalog {
        val current = version()
        require(version == null || version == current) { "Content version unavailable" }
        return ContentCatalog(current, cards(language))
    }
}
