package app.hannun.core.domain.usecase

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.SessionRules

data class SkipOutcome(
    val view: SessionView,
)

/**
 * Removes the current card from the session without rating it (for example its photo cannot load).
 * Skips are not counted, not scheduled and cannot be undone.
 */
class SkipCard(
    private val store: LearningStore,
) {
    suspend operator fun invoke(
        sessionId: SessionId,
        expectedCardId: CardId,
    ): DomainResult<SkipOutcome, RateError> =
        guardStorage(RateError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(RateError.SessionNotFound)
                if (session.status != SessionStatus.ACTIVE) {
                    return@transaction DomainResult.Err(RateError.SessionNotActive)
                }
                val events = tx.events(sessionId)
                val cursor = SessionRules.view(session, events).cursorCard
                if (cursor != expectedCardId) {
                    return@transaction DomainResult.Err(RateError.CardMismatch(cursor))
                }
                val skipped = session.copy(skippedCardIds = session.skippedCardIds + expectedCardId)
                val updated = skipped.copy(status = SessionRules.statusFor(skipped, events))
                tx.saveSession(updated)
                DomainResult.Ok(SkipOutcome(SessionRules.view(updated, events)))
            }
        }
}
