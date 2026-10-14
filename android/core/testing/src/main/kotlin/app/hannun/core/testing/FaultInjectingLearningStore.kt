package app.hannun.core.testing

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction

/**
 * Decorator that throws on a chosen operation so tests can prove a failure in the middle of a
 * transaction leaves the wrapped store untouched.
 */
class FaultInjectingLearningStore(
    private val delegate: LearningStore,
) : LearningStore {
    enum class Operation { SAVE_SESSION, SAVE_EVENT, SAVE_PROGRESS, DELETE_PROGRESS }

    @Volatile
    var failOn: Operation? = null

    override suspend fun <T> transaction(block: suspend (LearningTransaction) -> T): T =
        delegate.transaction { inner -> block(Faulty(inner)) }

    private inner class Faulty(
        private val inner: LearningTransaction,
    ) : LearningTransaction by inner {
        private fun maybeFail(operation: Operation) {
            if (failOn == operation) throw IllegalStateException("injected failure on $operation")
        }

        override suspend fun saveSession(session: Session) {
            maybeFail(Operation.SAVE_SESSION)
            inner.saveSession(session)
        }

        override suspend fun saveEvent(event: RatingEvent) {
            maybeFail(Operation.SAVE_EVENT)
            inner.saveEvent(event)
        }

        override suspend fun saveProgress(progress: Progress) {
            maybeFail(Operation.SAVE_PROGRESS)
            inner.saveProgress(progress)
        }

        override suspend fun deleteProgress(cardId: CardId) {
            maybeFail(Operation.DELETE_PROGRESS)
            inner.deleteProgress(cardId)
        }

        override suspend fun session(id: SessionId): Session? = inner.session(id)

        override suspend fun event(id: EventId): RatingEvent? = inner.event(id)
    }
}
