package app.hannun.core.domain.rules

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView

/**
 * Pure derivation of everything about a session's progress from its immutable plan, its skipped set
 * and its rating events. Nothing here is stored, so counts cannot disagree with the events.
 */
object SessionRules {
    /** Withdrawals skip only unfinished cards. Stored evaluations and progress remain historical facts. */
    fun reconcileAvailability(
        session: Session,
        events: List<RatingEvent>,
        available: Set<CardId>,
    ): Session {
        if (!session.status.isOpen) return session
        val valid = events.filter { it.isValid }
        val rated = valid.mapTo(HashSet()) { it.cardId }
        val unavailable = session.orderedCardIds.filter { it !in available && it !in rated }
        val undo = session.undoableEventId?.takeIf { id -> valid.any { it.id == id && it.cardId in available } }
        val adjusted = session.copy(skippedCardIds = session.skippedCardIds + unavailable, undoableEventId = undo)
        return adjusted.copy(status = statusFor(adjusted, events))
    }

    fun view(
        session: Session,
        events: List<RatingEvent>,
    ): SessionView {
        val valid = events.filter { it.isValid }
        val rated = valid.mapTo(HashSet()) { it.cardId }
        val unfinished = session.orderedCardIds.filter { it !in rated && it !in session.skippedCardIds }
        val gotIt = valid.count { it.rating == Rating.GOT_IT }
        return SessionView(
            session = session,
            cursorCard = unfinished.firstOrNull(),
            plannedCount = session.orderedCardIds.size - session.skippedCardIds.size,
            completedCount = valid.size,
            gotItCount = gotIt,
            againCount = valid.size - gotIt,
            skippedCount = session.skippedCardIds.size,
            remainingCount = unfinished.size,
            missedCardIds = valid.filter { it.rating == Rating.AGAIN }.map { it.cardId },
        )
    }

    /**
     * Status an open session should have after its cards or events changed. Sessions that are no
     * longer open keep their status.
     */
    fun statusFor(
        session: Session,
        events: List<RatingEvent>,
    ): SessionStatus {
        if (!session.status.isOpen) return session.status
        val view = view(session, events)
        return when {
            view.remainingCount > 0 -> SessionStatus.ACTIVE
            view.completedCount > 0 -> SessionStatus.RESULT_PENDING
            else -> SessionStatus.UNAVAILABLE
        }
    }
}
