package app.hannun.core.data.content

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.port.ContentRepository

class InstalledContentRepository(
    private val store: InstalledPackStore,
    private val onFallback: (CardId, AppLanguage) -> Unit = { _, _ -> },
) : ContentRepository {
    override suspend fun version(): String = store.active().pack.version

    override suspend fun cards(language: AppLanguage): List<LocalizedCard> = catalog(language).cards

    override suspend fun catalog(
        language: AppLanguage,
        version: String?,
    ): ContentCatalog {
        val snapshot = if (version == null) store.active() else store.version(version)
        return ContentCatalog(snapshot.pack.version, snapshot.pack.localizedCards(language, onFallback, snapshot.source))
    }
}
