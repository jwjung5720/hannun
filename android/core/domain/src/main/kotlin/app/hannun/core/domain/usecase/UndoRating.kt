package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.SessionRules

data class UndoOutcome(
    /** Progress of the card after the undo, or null when the card had never been rated before. */
    val restoredProgress: Progress?,
    val view: SessionView,
)

sealed interface UndoError {
    data object SessionNotFound : UndoError

    /** Completed, abandoned or unavailable sessions can never be changed. */
    data object SessionNotActive : UndoError

    /** No rating is cancellable: none made yet, already undone, or the right expired by resuming. */
    data object NothingToUndo : UndoError

    data object StorageFailure : UndoError
}

/** Cancels the most recent rating of an open session and restores the card's previous progress. */
class UndoRating(
    private val store: LearningStore,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(sessionId: SessionId): DomainResult<UndoOutcome, UndoError> =
        guardStorage(UndoError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(UndoError.SessionNotFound)
                if (!session.status.isOpen) return@transaction DomainResult.Err(UndoError.SessionNotActive)
                val eventId = session.undoableEventId ?: return@transaction DomainResult.Err(UndoError.NothingToUndo)
                val event = tx.event(eventId)
                // The pointer must name a live rating of *this* session; anything else is corrupt state
                // and must not be allowed to rewrite another session's progress.
                if (event == null || !event.isValid || event.sessionId != sessionId) {
                    return@transaction DomainResult.Err(UndoError.NothingToUndo)
                }

                val previous = event.previous
                if (previous == null) tx.deleteProgress(event.cardId) else tx.saveProgress(previous)

                val undone = event.copy(undoneAt = time.now())
                tx.saveEvent(undone)
                val events = tx.events(sessionId)
                val reopened = session.copy(undoableEventId = null)
                val updated = reopened.copy(status = SessionRules.statusFor(reopened, events))
                tx.saveSession(updated)
                DomainResult.Ok(UndoOutcome(previous, SessionRules.view(updated, events)))
            }
        }
}
