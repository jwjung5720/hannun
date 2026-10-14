package app.hannun.core.testing

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Immutable copy of everything stored; use it to assert "nothing changed". */
data class StoreSnapshot(
    val sessions: Map<SessionId, Session>,
    val events: List<RatingEvent>,
    val progress: Map<CardId, Progress>,
)

/**
 * In-memory [LearningStore]. Transactions are serialized by a mutex and commit by replacing the whole
 * state, so a throwing block leaves no trace. It must behave exactly like the Room adapter
 * (enforced by `LearningStoreContract`).
 */
class InMemoryLearningStore : LearningStore {
    private val mutex = Mutex()

    @Volatile
    private var committed = StoreSnapshot(emptyMap(), emptyList(), emptyMap())

    fun snapshot(): StoreSnapshot = committed

    override suspend fun <T> transaction(block: suspend (LearningTransaction) -> T): T =
        mutex.withLock {
            val working = WorkingTransaction(committed)
            val result = block(working)
            committed = working.toSnapshot()
            result
        }

    private class WorkingTransaction(
        initial: StoreSnapshot,
    ) : LearningTransaction {
        private val sessions = LinkedHashMap(initial.sessions)
        private val events = ArrayList(initial.events)
        private val progress = LinkedHashMap(initial.progress)

        fun toSnapshot() = StoreSnapshot(LinkedHashMap(sessions), ArrayList(events), LinkedHashMap(progress))

        override suspend fun session(id: SessionId): Session? = sessions[id]

        override suspend fun openSession(): Session? = sessions.values.firstOrNull { it.status.isOpen }

        override suspend fun saveSession(session: Session) {
            val otherOpen = sessions.values.any { it.status.isOpen && it.id != session.id }
            check(!(session.status.isOpen && otherOpen)) { "a second open session would exist" }
            sessions[session.id] = session
        }

        override suspend fun events(sessionId: SessionId): List<RatingEvent> = events.filter { it.sessionId == sessionId }

        override suspend fun event(id: EventId): RatingEvent? = events.firstOrNull { it.id == id }

        override suspend fun saveEvent(event: RatingEvent) {
            val index = events.indexOfFirst { it.id == event.id }
            val duplicateValid =
                event.isValid &&
                    events.any {
                        it.id != event.id && it.isValid && it.sessionId == event.sessionId && it.cardId == event.cardId
                    }
            check(!duplicateValid) { "card ${event.cardId.value} already has a valid rating in this session" }
            if (index >= 0) events[index] = event else events.add(event)
        }

        override suspend fun progress(cardId: CardId): Progress? = progress[cardId]

        override suspend fun allProgress(): Map<CardId, Progress> = LinkedHashMap(progress)

        override suspend fun saveProgress(progress: Progress) {
            this.progress[progress.cardId] = progress
        }

        override suspend fun deleteProgress(cardId: CardId) {
            progress.remove(cardId)
        }
    }
}
