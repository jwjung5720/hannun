package app.hannun.core.domain.port

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.LocalizedCard

/** Validated, published, non-withdrawn cards only. Drafts are never learner-facing. */
interface ContentRepository {
    suspend fun version(): String

    suspend fun cards(language: AppLanguage): List<LocalizedCard>
}
