package app.hannun.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.domain.port.ChallengeTransaction
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import java.time.Instant

class RoomChallengeStore(
    private val database: LearningDatabase,
    private val logger: Logger = NoopLogger,
) : ChallengeStore {
    override suspend fun <T> transaction(block: suspend (ChallengeTransaction) -> T): T =
        database.writeMutex.withLock {
            database.withTransaction { block(Transaction(database.challengeDao(), logger)) }
        }

    private class Transaction(
        private val dao: ChallengeDao,
        private val logger: Logger,
    ) : ChallengeTransaction {
        override suspend fun latestSession(): ChallengeSession? = dao.latestSession()?.let { session(it.sessionId) }

        private fun <T> decode(block: () -> T): T? =
            try {
                block()
            } catch (_: Exception) {
                logger.warn("ChallengeStore") { "Skipped invalid challenge row" }
                null
            }

        override suspend fun session(id: String): ChallengeSession? =
            dao.session(id)?.let { row ->
                decode {
                    val array = JSONArray(row.activityIds)
                    require(array.length() in 1..100)
                    val ids = (0 until array.length()).map { requireNotNull(array.get(it) as? String) }
                    ChallengeSession(
                        row.sessionId,
                        row.catalogVersion,
                        row.lessonId,
                        ids,
                        row.cursor,
                        Instant.ofEpochMilli(row.startedAt),
                    )
                }
            }

        override suspend fun saveSession(session: ChallengeSession) =
            dao.saveSession(
                ChallengeSessionEntity(
                    session.id,
                    session.catalogVersion,
                    session.lessonId,
                    JSONArray(session.activityIds).toString(),
                    session.cursor,
                    session.startedAt.toEpochMilli(),
                ),
            )

        override suspend fun attempts(sessionId: String): List<ChallengeAttempt> =
            dao.attempts(sessionId).mapNotNull { row ->
                decode {
                    ChallengeAttempt(
                        row.attemptId,
                        row.sessionId,
                        row.activityId,
                        row.choiceId,
                        row.correct,
                        Instant.ofEpochMilli(row.answeredAt),
                    )
                }
            }

        override suspend fun insertAttempt(attempt: ChallengeAttempt) =
            try {
                dao.insertAttempt(
                    ChallengeAttemptEntity(
                        attempt.id,
                        attempt.sessionId,
                        attempt.activityId,
                        attempt.choiceId,
                        attempt.correct,
                        attempt.answeredAt.toEpochMilli(),
                    ),
                )
            } catch (failure: SQLiteConstraintException) {
                throw IllegalStateException("Duplicate or orphan challenge response", failure)
            }
    }
}
