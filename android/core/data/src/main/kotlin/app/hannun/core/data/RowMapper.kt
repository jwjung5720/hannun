package app.hannun.core.data

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.RatingEvent
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.Logger
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate

internal class RowMapper(
    private val logger: Logger,
) {
    private fun <T> decode(
        table: String,
        block: () -> T,
    ): T? =
        try {
            block()
        } catch (_: IllegalArgumentException) {
            logger.warn("RowMapper") { "Skipped invalid $table row" }
            null
        } catch (_: java.time.DateTimeException) {
            logger.warn("RowMapper") { "Skipped invalid $table date" }
            null
        } catch (_: org.json.JSONException) {
            logger.warn("RowMapper") { "Skipped invalid $table JSON" }
            null
        }

    fun progress(row: ProgressEntity): Progress? =
        decode("card_progress") {
            Progress(
                CardId(row.cardId),
                row.consecutiveKnown,
                LocalDate.parse(row.dueDate),
                Rating.valueOf(row.lastRating),
                Instant.ofEpochMilli(row.lastReviewedAt),
            )
        }

    fun session(row: SessionEntity): Session? =
        decode("session") {
            Session(
                SessionId(row.sessionId),
                row.packVersion,
                SessionMode.valueOf(row.mode),
                if (row.categoryFilter == "ALL") CategoryFilter.All else CategoryFilter.Only(Category.valueOf(row.categoryFilter)),
                cards(row.orderedCardIds),
                cards(row.skippedCardIds).toSet(),
                SessionStatus.valueOf(row.status),
                row.undoableEventId?.let(::EventId),
                Instant.ofEpochMilli(row.startedAt),
                row.completedAt?.let(Instant::ofEpochMilli),
            )
        }

    fun event(row: EventEntity): RatingEvent? =
        decode("rating_event") {
            val fields = listOf(row.previousConsecutiveKnown, row.previousDueDate, row.previousLastRating, row.previousLastReviewedAt)
            require(fields.all { it == null } || fields.none { it == null })
            val previous =
                if (fields.all { it == null }) {
                    null
                } else {
                    Progress(
                        CardId(row.cardId),
                        requireNotNull(row.previousConsecutiveKnown),
                        LocalDate.parse(requireNotNull(row.previousDueDate)),
                        Rating.valueOf(requireNotNull(row.previousLastRating)),
                        Instant.ofEpochMilli(requireNotNull(row.previousLastReviewedAt)),
                    )
                }
            RatingEvent(
                EventId(row.eventId),
                SessionId(row.sessionId),
                CardId(row.cardId),
                Rating.valueOf(row.rating),
                previous,
                Instant.ofEpochMilli(row.createdAt),
                row.undoneAt?.let(Instant::ofEpochMilli),
            )
        }

    private fun cards(json: String): List<CardId> {
        val array = JSONArray(json)
        return List(array.length()) { index ->
            val value = array.get(index)
            require(value is String)
            CardId(value)
        }
    }
}

internal fun Progress.toEntity() =
    ProgressEntity(cardId.value, consecutiveKnown, dueDate.toString(), lastRating.name, lastReviewedAt.toEpochMilli())

internal fun Session.toEntity() =
    SessionEntity(
        id.value,
        packVersion,
        mode.name,
        when (val selected = filter) {
            CategoryFilter.All -> "ALL"
            is CategoryFilter.Only -> selected.category.name
        },
        JSONArray(orderedCardIds.map { it.value }).toString(),
        JSONArray(skippedCardIds.map { it.value }).toString(),
        status.name,
        startedAt.toEpochMilli(),
        completedAt?.toEpochMilli(),
        undoableEventId?.value,
    )

internal fun RatingEvent.toEntity(order: Long) =
    EventEntity(
        id.value,
        sessionId.value,
        cardId.value,
        rating.name,
        previous?.consecutiveKnown,
        previous?.dueDate?.toString(),
        previous?.lastRating?.name,
        previous?.lastReviewedAt?.toEpochMilli(),
        createdAt.toEpochMilli(),
        undoneAt?.toEpochMilli(),
        order,
    )
