package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.rules.normalizedSignSearchText

/** Offline lookup is independent of ratings and never mutates learning progress. */
class SearchSigns {
    operator fun invoke(
        cards: List<LocalizedCard>,
        query: String,
        category: Category? = null,
    ): List<LocalizedCard> {
        val terms = normalizedSignSearchText(query).split(Regex("\\s+")).filter(String::isNotEmpty)
        return cards.filter { localized ->
            val card = localized.card
            val text = localized.content.translation
            (category == null || card.category == category) &&
                terms.all { term ->
                    normalizedSignSearchText(
                        listOfNotNull(
                            card.koreanText,
                            text.meaning,
                            text.context,
                            text.phraseKorean,
                            text.phraseText,
                            text.reading,
                            text.note,
                        ).joinToString(" "),
                    ).contains(term)
                }
        }
    }
}
