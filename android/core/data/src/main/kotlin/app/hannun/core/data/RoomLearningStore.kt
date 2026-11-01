package app.hannun.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import app.hannun.core.domain.port.ProgressResetter
import kotlinx.coroutines.sync.withLock

class RoomLearningStore(
    private val database: LearningDatabase,
    logger: Logger = NoopLogger,
) : LearningStore,
    ProgressResetter {
    private val mapper = RowMapper(logger)

    override suspend fun <T> transaction(block: suspend (LearningTransaction) -> T): T =
        database.writeMutex.withLock {
            database.withTransaction { block(Transaction(database.learningDao(), mapper)) }
        }

    /** Only learning tables belong to reset; settings and installed packs are independent stores. */
    override suspend fun resetProgress() =
        database.writeMutex.withLock {
            database.withTransaction {
                database.glanceDao().deleteAll()
                database.challengeDao().deleteAttempts()
                database.challengeDao().deleteSessions()
                database.learningDao().deleteEvents()
                database.learningDao().deleteSessions()
                database.learningDao().deleteAllProgress()
            }
        }

    private class Transaction(
        private val dao: LearningDao,
        private val mapper: RowMapper,
    ) : LearningTransaction {
        override suspend fun session(id: SessionId): Session? = dao.session(id.value)?.let(mapper::session)

        override suspend fun openSession(): Session? = dao.openSession()?.let(mapper::session)

        override suspend fun saveSession(session: Session) =
            constraints {
                if (dao.session(session.id.value) == null) dao.insertSession(session.toEntity()) else dao.updateSession(session.toEntity())
            }

        override suspend fun events(sessionId: SessionId): List<RatingEvent> = dao.events(sessionId.value).mapNotNull(mapper::event)

        override suspend fun event(id: EventId): RatingEvent? = dao.event(id.value)?.let(mapper::event)

        override suspend fun saveEvent(event: RatingEvent) =
            constraints {
                val existing = dao.event(event.id.value)
                if (existing == null) {
                    dao.insertEvent(event.toEntity(dao.nextEventOrder()))
                } else {
                    dao.updateEvent(event.toEntity(existing.savedOrder))
                }
            }

        override suspend fun progress(cardId: CardId): Progress? = dao.progress(cardId.value)?.let(mapper::progress)

        override suspend fun allProgress(): Map<CardId, Progress> = dao.allProgress().mapNotNull(mapper::progress).associateBy { it.cardId }

        override suspend fun saveProgress(progress: Progress) = dao.saveProgress(progress.toEntity())

        override suspend fun deleteProgress(cardId: CardId) = dao.deleteProgress(cardId.value)

        private suspend fun constraints(block: suspend () -> Unit) {
            try {
                block()
            } catch (cause: SQLiteConstraintException) {
                throw IllegalStateException("Learning storage constraint violated", cause)
            }
        }
    }
}
