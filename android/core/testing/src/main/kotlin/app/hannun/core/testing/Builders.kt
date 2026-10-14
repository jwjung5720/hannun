package app.hannun.core.testing

import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import java.time.Instant
import java.time.LocalDate

/** Test data builders: state only the fields a test cares about. */
fun aCard(
    id: String = "card",
    category: Category = Category.DAILY,
) = Card(CardId(id), category)

fun aProgress(
    id: String = "card",
    consecutiveKnown: Int = 1,
    dueDate: LocalDate = LocalDate.parse("2026-10-14"),
    lastRating: Rating = Rating.GOT_IT,
    lastReviewedAt: Instant = Instant.parse("2026-10-01T00:00:00Z"),
) = Progress(CardId(id), consecutiveKnown, dueDate, lastRating, lastReviewedAt)
