package app.hannun.core.testing

import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeSession
import app.hannun.core.domain.port.ChallengeStore
import app.hannun.core.domain.port.ChallengeTransaction
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class InMemoryChallengeStore : ChallengeStore {
    private val mutex = Mutex()
    private var sessions = emptyMap<String, ChallengeSession>()
    private var attempts = emptyList<ChallengeAttempt>()

    override suspend fun <T> transaction(block: suspend (ChallengeTransaction) -> T): T =
        mutex.withLock {
            val workingSessions = sessions.toMutableMap()
            val workingAttempts = attempts.toMutableList()
            val tx =
                object : ChallengeTransaction {
                    override suspend fun session(id: String): ChallengeSession? = workingSessions[id]

                    override suspend fun latestSession(): ChallengeSession? =
                        workingSessions.values.maxWithOrNull(compareBy<ChallengeSession> { it.startedAt }.thenBy { it.id })

                    override suspend fun saveSession(session: ChallengeSession) {
                        workingSessions[session.id] =
                            session.copy(activityIds = session.activityIds.toList())
                    }

                    override suspend fun attempts(sessionId: String): List<ChallengeAttempt> =
                        workingAttempts.filter {
                            it.sessionId ==
                                sessionId
                        }

                    override suspend fun insertAttempt(attempt: ChallengeAttempt) {
                        check(attempt.sessionId in workingSessions)
                        check(
                            workingAttempts.none {
                                it.id == attempt.id ||
                                    (it.sessionId == attempt.sessionId && it.activityId == attempt.activityId)
                            },
                        )
                        workingAttempts.add(attempt)
                    }
                }
            val result = block(tx)
            sessions = workingSessions.toMap()
            attempts = workingAttempts.toList()
            result
        }
}
