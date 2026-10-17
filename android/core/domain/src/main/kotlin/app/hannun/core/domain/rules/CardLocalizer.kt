package app.hannun.core.domain.rules

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CardTranslation
import app.hannun.core.domain.model.LocalizedContent
import app.hannun.core.domain.model.PublicationStatus

object CardLocalizer {
    fun localize(
        cardId: CardId,
        translations: Map<String, CardTranslation>,
        language: AppLanguage,
        onFallback: (CardId, AppLanguage) -> Unit = { _, _ -> },
    ): LocalizedContent {
        val preferred = translations[language.tag]?.takeIf { it.status == PublicationStatus.PUBLISHED }
        if (preferred != null) return LocalizedContent(preferred, language, false)
        val english =
            requireNotNull(translations[AppLanguage.EN.tag]?.takeIf { it.status == PublicationStatus.PUBLISHED }) {
                "No published English fallback for ${cardId.value}"
            }
        onFallback(cardId, language)
        return LocalizedContent(english, AppLanguage.EN, true)
    }
}
