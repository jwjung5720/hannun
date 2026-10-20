package app.hannun.app

import app.hannun.core.data.content.PackLoader
import app.hannun.core.data.content.PackSource
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.port.ContentRepository

/** Device testing only: keeps draft status and original pack identity without inventing reviews. */
internal class DebugDraftContentRepository(
    private val production: ContentRepository,
    private val loader: PackLoader,
    private val source: PackSource,
    private val draftLabel: (String) -> String,
) : ContentRepository {
    override suspend fun version(): String = production.version()

    override suspend fun cards(language: AppLanguage): List<LocalizedCard> = catalog(language).cards

    override suspend fun catalog(
        language: AppLanguage,
        version: String?,
    ): ContentCatalog {
        val catalog = production.catalog(language, version)
        if (catalog.cards.isNotEmpty()) return catalog
        val pack = loader.load()
        if (catalog.version != pack.version) return catalog
        return ContentCatalog(
            pack.version,
            pack.cards.filter { it.id !in pack.withdrawn }.mapNotNull { card ->
                val actualLanguage = if (language.tag in card.translations) language else AppLanguage.EN
                val translation = card.translations[actualLanguage.tag] ?: return@mapNotNull null
                LocalizedCard(
                    card.copy(image = source.mediaUri(card.image), audio = source.mediaUri(card.audio)),
                    LocalizedContent(
                        translation.copy(meaning = draftLabel(translation.meaning)),
                        actualLanguage,
                        actualLanguage != language,
                    ),
                )
            },
        )
    }
}
