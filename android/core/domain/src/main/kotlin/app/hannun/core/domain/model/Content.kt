package app.hannun.core.domain.model

enum class AppLanguage(
    val tag: String,
) {
    EN("en"),
    JA("ja"),
}

enum class PublicationStatus { DRAFT, REVIEWED, PUBLISHED }

data class CardTranslation(
    val meaning: String,
    val context: String,
    val phraseKorean: String,
    val phraseText: String,
    val alt: String,
    val note: String?,
    val reading: String?,
    val status: PublicationStatus,
)

data class FocusRegion(
    val x: Double,
    val y: Double,
    val width: Double,
    val height: Double,
) {
    init {
        require(listOf(x, y, width, height).all { it.isFinite() && it in 0.0..1.0 })
        require(width > 0 && height > 0 && x + width <= 1.0 && y + height <= 1.0)
    }
}

data class ContentCard(
    val id: CardId,
    val revision: Int,
    val category: Category,
    val koreanText: String,
    val image: String,
    val audio: String,
    val focus: FocusRegion,
    val translations: Map<String, CardTranslation>,
)

data class ContentPack(
    val version: String,
    val cards: List<ContentCard>,
    val withdrawn: Set<CardId>,
)

data class LocalizedContent(
    val translation: CardTranslation,
    val language: AppLanguage,
    val fellBack: Boolean,
)

data class LocalizedCard(
    val card: ContentCard,
    val content: LocalizedContent,
)

/** Version and cards must be read together when content can be replaced at runtime. */
data class ContentCatalog(
    val version: String,
    val cards: List<LocalizedCard>,
)
