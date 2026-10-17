package app.hannun.core.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "card_progress")
data class ProgressEntity(
    @PrimaryKey @ColumnInfo(name = "card_id") val cardId: String,
    @ColumnInfo(name = "consecutive_known") val consecutiveKnown: Int,
    @ColumnInfo(name = "due_date") val dueDate: String,
    @ColumnInfo(name = "last_rating") val lastRating: String,
    @ColumnInfo(name = "last_reviewed_at") val lastReviewedAt: Long,
)

@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "pack_version") val packVersion: String,
    val mode: String,
    @ColumnInfo(name = "category_filter") val categoryFilter: String,
    @ColumnInfo(name = "ordered_card_ids") val orderedCardIds: String,
    @ColumnInfo(name = "skipped_card_ids") val skippedCardIds: String,
    val status: String,
    @ColumnInfo(name = "started_at") val startedAt: Long,
    @ColumnInfo(name = "completed_at") val completedAt: Long?,
    @ColumnInfo(name = "undoable_event_id") val undoableEventId: String?,
)

@Entity(
    tableName = "rating_event",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["session_id"],
            childColumns = ["session_id"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["session_id", "created_at"], name = "ix_rating_session")],
)
data class EventEntity(
    @PrimaryKey @ColumnInfo(name = "event_id") val eventId: String,
    @ColumnInfo(name = "session_id") val sessionId: String,
    @ColumnInfo(name = "card_id") val cardId: String,
    val rating: String,
    @ColumnInfo(name = "prev_consecutive_known") val previousConsecutiveKnown: Int?,
    @ColumnInfo(name = "prev_due_date") val previousDueDate: String?,
    @ColumnInfo(name = "prev_last_rating") val previousLastRating: String?,
    @ColumnInfo(name = "prev_last_reviewed_at") val previousLastReviewedAt: Long?,
    @ColumnInfo(name = "created_at") val createdAt: Long,
    @ColumnInfo(name = "undone_at") val undoneAt: Long?,
    @ColumnInfo(name = "saved_order", defaultValue = "0") val savedOrder: Long,
)
