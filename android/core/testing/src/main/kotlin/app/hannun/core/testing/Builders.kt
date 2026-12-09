package app.hannun.core.testing

import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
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

fun aSession(
    id: String = "session",
    cardIds: List<String> = listOf("c1", "c2", "c3"),
    status: SessionStatus = SessionStatus.ACTIVE,
    mode: SessionMode = SessionMode.TODAY,
    undoableEventId: String? = null,
) = Session(
    id = SessionId(id),
    packVersion = "pack-1",
    mode = mode,
    filter = CategoryFilter.All,
    orderedCardIds = cardIds.map(::CardId),
    skippedCardIds = emptySet(),
    status = status,
    undoableEventId = undoableEventId?.let(::EventId),
    startedAt = Instant.parse("2026-10-14T00:00:00Z"),
    completedAt = null,
)

fun anEvent(
    id: String,
    session: SessionId = SessionId("session"),
    card: String = "c1",
    rating: Rating = Rating.GOT_IT,
    previous: Progress? = null,
    undoneAt: Instant? = null,
) = RatingEvent(
    id = EventId(id),
    sessionId = session,
    cardId = CardId(card),
    rating = rating,
    previous = previous,
    createdAt = Instant.parse("2026-10-14T00:00:00Z"),
    undoneAt = undoneAt,
)
