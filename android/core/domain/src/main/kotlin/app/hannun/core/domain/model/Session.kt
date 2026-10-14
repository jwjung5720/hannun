package app.hannun.core.domain.model

import java.time.Instant

enum class SessionStatus {
    /** Cards remain to be rated. */
    ACTIVE,

    /** Every planned card is rated or skipped; the result screen is showing. */
    RESULT_PENDING,

    /** Result left (home / next session) or recovered after a restart. Undo is no longer possible. */
    COMPLETED,

    /** Replaced by a new session before it finished. Ratings made so far stay saved. */
    ABANDONED,

    /** Every card was skipped without a single rating; there is nothing to show as a result. */
    UNAVAILABLE,
    ;

    /** At most one session may be open at a time (invariant I8). */
    val isOpen: Boolean get() = this == ACTIVE || this == RESULT_PENDING
}

/**
 * One learning session. [orderedCardIds] is fixed at creation; progress through it is derived from
 * the rating events and [skippedCardIds] (see SessionRules) so counts can never drift apart.
 *
 * @property undoableEventId the single rating that may still be undone, or null (ADR: single level undo).
 */
data class Session(
    val id: SessionId,
    val packVersion: String,
    val mode: SessionMode,
    val filter: CategoryFilter,
    val orderedCardIds: List<CardId>,
    val skippedCardIds: Set<CardId>,
    val status: SessionStatus,
    val undoableEventId: EventId?,
    val startedAt: Instant,
    val completedAt: Instant?,
) {
    init {
        require(orderedCardIds.isNotEmpty()) { "a session needs at least one card" }
        require(orderedCardIds.toSet().size == orderedCardIds.size) { "session cards must be unique" }
        require(orderedCardIds.containsAll(skippedCardIds)) { "skipped cards must belong to the session" }
    }
}

/**
 * A single rating action.
 *
 * @property previous progress before this rating, or null when the card had never been rated.
 * @property undoneAt set when the rating was cancelled; the row is kept for auditing.
 */
data class RatingEvent(
    val id: EventId,
    val sessionId: SessionId,
    val cardId: CardId,
    val rating: Rating,
    val previous: Progress?,
    val createdAt: Instant,
    val undoneAt: Instant?,
) {
    val isValid: Boolean get() = undoneAt == null
}

/** Everything the UI needs to know about a session, derived from [Session] and its events. */
data class SessionView(
    val session: Session,
    /** The next card to show: first planned card that is neither rated nor skipped. */
    val cursorCard: CardId?,
    /** Planned cards excluding skipped ones; the denominator of "n / N". */
    val plannedCount: Int,
    val completedCount: Int,
    val gotItCount: Int,
    val againCount: Int,
    val skippedCount: Int,
    val remainingCount: Int,
    /** Cards rated AGAIN in this session, in rating order; the input of "practice missed signs". */
    val missedCardIds: List<CardId>,
)
