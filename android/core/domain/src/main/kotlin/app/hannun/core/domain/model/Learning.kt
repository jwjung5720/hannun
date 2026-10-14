package app.hannun.core.domain.model

import java.time.Instant
import java.time.LocalDate

/** Self rating. Physically left = [AGAIN], right = [GOT_IT] (ADR-09). */
enum class Rating { AGAIN, GOT_IT }

enum class Category { DAILY, TRANSPORT, SHOPPING, FOOD, SIGHTS }

/** "All" is a filter over categories, not a category itself. */
sealed interface CategoryFilter {
    data object All : CategoryFilter

    data class Only(
        val category: Category,
    ) : CategoryFilter

    fun matches(category: Category): Boolean =
        when (this) {
            All -> true
            is Only -> this.category == category
        }
}

enum class SessionMode { TODAY, REVIEW, PRACTICE }

/** The part of a card the learning rules need. Localized content lives in the content layer. */
data class Card(
    val id: CardId,
    val category: Category,
)

/**
 * Spaced review state of one card.
 *
 * @property consecutiveKnown how many times in a row the learner rated [Rating.GOT_IT]; 0 after AGAIN.
 * @property dueDate local calendar day (device zone at rating time) the card becomes due.
 */
data class Progress(
    val cardId: CardId,
    val consecutiveKnown: Int,
    val dueDate: LocalDate,
    val lastRating: Rating,
    val lastReviewedAt: Instant,
) {
    init {
        require(consecutiveKnown >= 0) { "consecutiveKnown must not be negative" }
    }
}
