package app.hannun.core.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "challenge_session")
data class ChallengeSessionEntity(
    @PrimaryKey @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "catalog_version") val catalogVersion: String,
    @ColumnInfo(name = "lesson_id") val lessonId: String,
    @ColumnInfo(name = "activity_ids") val activityIds: String,
    val cursor: Int,
    @ColumnInfo(name = "started_at") val startedAt: Long,
)

@Entity(
    tableName = "challenge_attempt",
    foreignKeys = [
        ForeignKey(
            entity = ChallengeSessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["session_id", "activity_id"], unique = true, name = "ux_challenge_response")],
)
data class ChallengeAttemptEntity(
    @PrimaryKey @ColumnInfo(name = "attempt_id") val attemptId: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "activity_id") val activityId: String,
    @ColumnInfo(name = "choice_id") val choiceId: String?,
    val correct: Boolean?,
    @ColumnInfo(name = "answered_at") val answeredAt: Long,
)
