package app.hannun.core.domain.port

import app.hannun.core.domain.model.ChallengeAttempt
import app.hannun.core.domain.model.ChallengeSession

/** Serialized transactions; exceptions roll back session and attempt writes together. */
interface ChallengeStore {
    suspend fun <T> transaction(block: suspend (ChallengeTransaction) -> T): T
}

interface ChallengeTransaction {
    suspend fun session(id: String): ChallengeSession?

    /** Recover even when the process died after commit but before navigation received the ID. */
    suspend fun latestSession(): ChallengeSession?

    suspend fun saveSession(session: ChallengeSession)

    suspend fun attempts(sessionId: String): List<ChallengeAttempt>

    /** Append-only: rejects duplicate attempt IDs and duplicate (session, activity) pairs. */
    suspend fun insertAttempt(attempt: ChallengeAttempt)
}
