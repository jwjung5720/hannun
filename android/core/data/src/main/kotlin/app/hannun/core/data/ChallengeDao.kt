package app.hannun.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Upsert

@Dao
interface ChallengeDao {
    @Query("SELECT * FROM challenge_session WHERE session_id = :id")
    suspend fun session(id: String): ChallengeSessionEntity?

    @Query("SELECT * FROM challenge_session ORDER BY started_at DESC, session_id DESC LIMIT 1")
    suspend fun latestSession(): ChallengeSessionEntity?

    @Upsert
    suspend fun saveSession(session: ChallengeSessionEntity)

    @Query("SELECT * FROM challenge_attempt WHERE session_id = :id ORDER BY answered_at, attempt_id")
    suspend fun attempts(id: String): List<ChallengeAttemptEntity>

    @Insert
    suspend fun insertAttempt(attempt: ChallengeAttemptEntity)

    @Query("DELETE FROM challenge_attempt")
    suspend fun deleteAttempts()

    @Query("DELETE FROM challenge_session")
    suspend fun deleteSessions()
}
