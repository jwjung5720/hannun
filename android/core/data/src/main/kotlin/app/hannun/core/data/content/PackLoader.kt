package app.hannun.core.data.content

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.ContentCatalog
import app.hannun.core.domain.model.ContentPack
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.PublicationStatus
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.rules.CardLocalizer
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

class PackLoader(
    private val source: PackSource,
    private val validator: PackValidator,
    private val io: CoroutineDispatcher,
) {
    suspend fun load(): ContentPack = withContext(io) { validator.validate(source) }
}

class PackContentRepository(
    private val loader: PackLoader,
    private val onFallback: (CardId, AppLanguage) -> Unit = { _, _ -> },
) : ContentRepository {
    private val mutex = Mutex()
    private var cached: ContentPack? = null

    private suspend fun pack(): ContentPack =
        mutex.withLock {
            cached ?: loader.load().also { cached = it }
        }

    override suspend fun version(): String = pack().version

    override suspend fun cards(language: AppLanguage): List<LocalizedCard> {
        val pack = pack()
        return pack.localizedCards(language, onFallback)
    }

    override suspend fun catalog(
        language: AppLanguage,
        version: String?,
    ): ContentCatalog {
        val pack = pack()
        require(version == null || version == pack.version) { "Content version unavailable" }
        return ContentCatalog(pack.version, pack.localizedCards(language, onFallback))
    }
}

internal fun ContentPack.localizedCards(
    language: AppLanguage,
    onFallback: (CardId, AppLanguage) -> Unit,
    source: PackSource? = null,
): List<LocalizedCard> =
    cards
        .filter {
            it.id !in withdrawn && it.translations["en"]?.status == PublicationStatus.PUBLISHED
        }.map { card ->
            val localized = CardLocalizer.localize(card.id, card.translations, language, onFallback)
            val media =
                if (source ==
                    null
                ) {
                    card
                } else {
                    card.copy(image = source.mediaUri(card.image), audio = source.mediaUri(card.audio))
                }
            LocalizedCard(media, localized)
        }
