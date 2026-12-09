package app.hannun.core.data

import android.database.sqlite.SQLiteConstraintException
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.withTransaction
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.port.GlanceStore
import app.hannun.core.domain.port.Logger
import app.hannun.core.domain.port.NoopLogger
import kotlinx.coroutines.sync.withLock
import java.time.Instant

@Entity(tableName = "glance_trial")
data class GlanceTrialEntity(
    @PrimaryKey @ColumnInfo(name = "trial_id") val id: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    @ColumnInfo(name = "exposure_ms") val exposureMs: Int,
    @ColumnInfo(name = "shown_ms") val shownMs: Int,
    @ColumnInfo(name = "choice_id") val choice: String,
    @ColumnInfo(name = "answered_at") val answeredAt: Long,
)

@Dao
interface GlanceDao {
    @Query("SELECT * FROM glance_trial ORDER BY answered_at, trial_id")
    suspend fun trials(): List<GlanceTrialEntity>

    @Insert
    suspend fun insert(row: GlanceTrialEntity)

    @Query("DELETE FROM glance_trial")
    suspend fun deleteAll()
}

/** Glance practice is learning progress: [RoomLearningStore.resetProgress] removes it atomically. */
class RoomGlanceStore(
    private val database: LearningDatabase,
    private val logger: Logger = NoopLogger,
) : GlanceStore {
    override suspend fun trials(): List<GlanceTrial> =
        database.glanceDao().trials().mapNotNull { row ->
            try {
                GlanceTrial(
                    row.id,
                    row.sessionId,
                    CardId(row.cardId),
                    row.exposureMs,
                    row.shownMs,
                    CardId(row.choice),
                    Instant.ofEpochMilli(row.answeredAt),
                )
            } catch (_: Exception) {
                logger.warn("GlanceStore") { "Skipped invalid glance row" }
                null
            }
        }

    override suspend fun insert(trial: GlanceTrial) =
        database.writeMutex.withLock {
            database.withTransaction {
                try {
                    database.glanceDao().insert(
                        GlanceTrialEntity(
                            trial.id,
                            trial.sessionId,
                            trial.cardId.value,
                            trial.exposureMs,
                            trial.shownMs,
                            trial.choice.value,
                            trial.answeredAt.toEpochMilli(),
                        ),
                    )
                } catch (failure: SQLiteConstraintException) {
                    throw IllegalStateException("Duplicate glance trial", failure)
                }
            }
        }
}
