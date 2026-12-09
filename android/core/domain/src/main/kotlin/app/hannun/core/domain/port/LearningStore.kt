package app.hannun.core.domain.port

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId

/**
 * Outbound port: transactional persistence of learning state.
 *
 * Business rules (rate, undo, skip, ...) live in the domain use cases and run **inside** one
 * transaction, so any adapter (Room, in-memory) only has to provide atomic storage. Every adapter must
 * pass `LearningStoreContract`.
 */
interface LearningStore {
    /**
     * Runs [block] atomically. If it throws, none of its writes are visible. Transactions are
     * serialized: two concurrent calls never interleave their reads and writes.
     */
    suspend fun <T> transaction(block: suspend (LearningTransaction) -> T): T
}

interface LearningTransaction {
    suspend fun session(id: SessionId): Session?

    /** The session that is ACTIVE or RESULT_PENDING, if any. */
    suspend fun openSession(): Session?

    /** Inserts or replaces. Throws [IllegalStateException] if it would create a second open session. */
    suspend fun saveSession(session: Session)

    /** Events of one session in the order they were first saved, including undone ones. */
    suspend fun events(sessionId: SessionId): List<RatingEvent>

    suspend fun event(id: EventId): RatingEvent?

    /**
     * Inserts or replaces by id. Throws [IllegalStateException] when a second *valid* event for the
     * same session and card would exist (backstop of invariant I2).
     */
    suspend fun saveEvent(event: RatingEvent)

    suspend fun progress(cardId: CardId): Progress?

    suspend fun allProgress(): Map<CardId, Progress>

    suspend fun saveProgress(progress: Progress)

    suspend fun deleteProgress(cardId: CardId)
}
