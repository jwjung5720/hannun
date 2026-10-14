package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.ReviewScheduler
import app.hannun.core.domain.rules.SessionRules

/**
 * @property expectedCardId the card the UI is showing; a mismatch means the screen is stale and
 * nothing is written.
 * @property eventId idempotency key generated before the gesture is committed, so retries are safe.
 */
data class RateCommand(
    val sessionId: SessionId,
    val expectedCardId: CardId,
    val rating: Rating,
    val eventId: EventId,
)

data class RatingOutcome(
    val event: RatingEvent,
    val progress: Progress,
    val view: SessionView,
)

sealed interface RateError {
    data object SessionNotFound : RateError

    data object SessionNotActive : RateError

    data class CardMismatch(
        val actual: CardId?,
    ) : RateError

    /** The event id was already used for a different or cancelled rating. */
    data object DuplicateEvent : RateError

    data object StorageFailure : RateError
}

/** Records one self rating atomically: event, review progress and session status change together. */
class RateCard(
    private val store: LearningStore,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(command: RateCommand): DomainResult<RatingOutcome, RateError> =
        guardStorage(RateError.StorageFailure) {
            store.transaction { tx -> apply(tx, command) }
        }

    private suspend fun apply(
        tx: LearningTransaction,
        command: RateCommand,
    ): DomainResult<RatingOutcome, RateError> {
        tx.event(command.eventId)?.let { return replay(tx, it, command) }

        val session = tx.session(command.sessionId) ?: return DomainResult.Err(RateError.SessionNotFound)
        if (session.status != SessionStatus.ACTIVE) return DomainResult.Err(RateError.SessionNotActive)

        val events = tx.events(session.id)
        val cursor = SessionRules.view(session, events).cursorCard
        if (cursor != command.expectedCardId) return DomainResult.Err(RateError.CardMismatch(cursor))

        val stamp = time.stamp()
        val previous = tx.progress(cursor)
        val progress = ReviewScheduler.next(previous, command.rating, stamp, cursor)
        val event =
            RatingEvent(
                id = command.eventId,
                sessionId = session.id,
                cardId = cursor,
                rating = command.rating,
                previous = previous,
                createdAt = stamp.now,
                undoneAt = null,
            )
        val allEvents = events + event
        val updated =
            session.copy(
                undoableEventId = event.id,
                status = SessionRules.statusFor(session, allEvents),
            )
        tx.saveEvent(event)
        tx.saveProgress(progress)
        tx.saveSession(updated)
        return DomainResult.Ok(RatingOutcome(event, progress, SessionRules.view(updated, allEvents)))
    }

    private suspend fun replay(
        tx: LearningTransaction,
        existing: RatingEvent,
        command: RateCommand,
    ): DomainResult<RatingOutcome, RateError> {
        val sameAction =
            existing.sessionId == command.sessionId &&
                existing.cardId == command.expectedCardId &&
                existing.rating == command.rating
        if (!sameAction || !existing.isValid) return DomainResult.Err(RateError.DuplicateEvent)
        val session = tx.session(existing.sessionId) ?: return DomainResult.Err(RateError.SessionNotFound)
        val progress = tx.progress(existing.cardId) ?: return DomainResult.Err(RateError.StorageFailure)
        return DomainResult.Ok(RatingOutcome(existing, progress, SessionRules.view(session, tx.events(session.id))))
    }
}
