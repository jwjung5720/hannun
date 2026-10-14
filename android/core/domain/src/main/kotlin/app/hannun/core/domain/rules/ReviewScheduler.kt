package app.hannun.core.domain.rules

import app.hannun.core.domain.TimeStamp
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.Rating

/**
 * Spaced review rule (PRD 7): AGAIN returns tomorrow; consecutive GOT_IT ratings return after
 * 3, 7, 14, then 30 days. The streak keeps counting past four but the interval stays at 30 days.
 *
 * Pure function: callers pass the [TimeStamp] so the day and the instant come from one clock reading.
 */
object ReviewScheduler {
    private val gotItDays = intArrayOf(3, 7, 14, 30)
    private const val AGAIN_DAYS = 1L

    fun next(
        previous: Progress?,
        rating: Rating,
        stamp: TimeStamp,
        cardId: CardId,
    ): Progress {
        val known =
            when (rating) {
                Rating.GOT_IT -> (previous?.consecutiveKnown ?: 0) + 1
                Rating.AGAIN -> 0
            }
        val days =
            when (rating) {
                Rating.AGAIN -> AGAIN_DAYS
                Rating.GOT_IT -> gotItDays[minOf(known - 1, gotItDays.lastIndex)].toLong()
            }
        return Progress(
            cardId = cardId,
            consecutiveKnown = known,
            dueDate = stamp.today.plusDays(days),
            lastRating = rating,
            lastReviewedAt = stamp.now,
        )
    }
}
