package app.hannun.core.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import androidx.room.Upsert

@Dao
abstract class LearningDao {
    @Query("SELECT * FROM session WHERE session_id = :id")
    abstract suspend fun session(id: String): SessionEntity?

    @Query("SELECT * FROM session WHERE status IN ('ACTIVE', 'RESULT_PENDING')")
    abstract suspend fun openSession(): SessionEntity?

    @Insert
    abstract suspend fun insertSession(session: SessionEntity)

    @Update
    abstract suspend fun updateSession(session: SessionEntity)

    @Query("SELECT * FROM rating_event WHERE session_id = :sessionId ORDER BY saved_order")
    abstract suspend fun events(sessionId: String): List<EventEntity>

    @Query("SELECT * FROM rating_event WHERE event_id = :id")
    abstract suspend fun event(id: String): EventEntity?

    @Query("SELECT COALESCE(MAX(saved_order), 0) + 1 FROM rating_event")
    abstract suspend fun nextEventOrder(): Long

    @Insert
    abstract suspend fun insertEvent(event: EventEntity)

    @Update
    abstract suspend fun updateEvent(event: EventEntity)

    @Query("SELECT * FROM card_progress WHERE card_id = :id")
    abstract suspend fun progress(id: String): ProgressEntity?

    @Query("SELECT * FROM card_progress")
    abstract suspend fun allProgress(): List<ProgressEntity>

    @Upsert
    abstract suspend fun saveProgress(progress: ProgressEntity)

    @Query("DELETE FROM card_progress WHERE card_id = :id")
    abstract suspend fun deleteProgress(id: String)

    @Query("DELETE FROM rating_event")
    abstract suspend fun deleteEvents()

    @Query("DELETE FROM session")
    abstract suspend fun deleteSessions()

    @Query("DELETE FROM card_progress")
    abstract suspend fun deleteAllProgress()
}
