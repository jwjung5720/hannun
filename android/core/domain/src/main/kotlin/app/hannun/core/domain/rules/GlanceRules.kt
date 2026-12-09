package app.hannun.core.domain.rules

import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceSessionStat
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.model.GlanceTrial.Companion.GLANCE_MAX_MS
import app.hannun.core.domain.model.GlanceTrial.Companion.GLANCE_MIN_MS
import app.hannun.core.domain.model.GlanceTrial.Companion.GLANCE_START_MS
import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Adaptive exposure per card: a 2-down-1-up staircase. Two correct answers in a row shorten the exposure by 20%; a miss
 * lengthens it by 25%. Levels are replayed from the answer history, the only stored truth.
 */
object GlanceRules {
    private const val SHORTER = 0.8
    private const val LONGER = 1.25
    private const val CHOICES = 4

    fun level(
        history: List<GlanceTrial>,
        card: CardId,
    ): Int {
        var exposure = GLANCE_START_MS
        var streak = 0
        // Room stores millisecond timestamps and breaks ties by ID. Use that same order live,
        // including when the device clock moves backwards, so reopening cannot change the level.
        history
            .filter { it.cardId == card }
            .sortedWith(compareBy<GlanceTrial> { it.answeredAt.toEpochMilli() }.thenBy { it.id })
            .forEach { trial ->
                if (trial.correct) {
                    streak++
                    if (streak == 2) {
                        exposure = maxOf(GLANCE_MIN_MS, (exposure * SHORTER).roundToInt())
                        streak = 0
                    }
                } else {
                    exposure = minOf(GLANCE_MAX_MS, (exposure * LONGER).roundToInt())
                    streak = 0
                }
            }
        return exposure
    }

    fun levels(history: List<GlanceTrial>): Map<CardId, Int> = history.map { it.cardId }.distinct().associateWith { level(history, it) }

    /** The slowest cards first (unseen cards start at the default), mixed with a seed so a session is reproducible. */
    fun plan(
        cards: List<CardId>,
        levels: Map<CardId, Int>,
        sessionId: String,
        size: Int = 10,
    ): List<CardId> {
        val ordered =
            cards.distinct().sortedWith(compareByDescending<CardId> { levels[it] ?: GLANCE_START_MS }.thenBy { it.value })
        if (ordered.isEmpty() || size <= 0) return emptyList()
        val picked = List(size) { ordered[it % ordered.size] }
        return picked.shuffled(Random(sessionId.hashCode()))
    }

    fun choices(
        target: CardId,
        pool: List<CardId>,
        seed: String,
    ): List<CardId> {
        val random = Random(seed.hashCode())
        val others =
            pool
                .distinct()
                .filter { it != target }
                .sortedBy { it.value }
                .shuffled(random)
                .take(CHOICES - 1)
        return (others + target).sortedBy { it.value }.shuffled(random)
    }

    fun sessions(history: List<GlanceTrial>): List<GlanceSessionStat> =
        history
            .groupBy { it.sessionId }
            .map { (id, trials) ->
                GlanceSessionStat(
                    id,
                    trials.minOf { it.answeredAt },
                    trials.size,
                    trials.count { it.correct },
                    trials.map { it.exposureMs }.average().roundToInt(),
                )
            }.sortedWith(compareBy<GlanceSessionStat> { it.startedAt }.thenBy { it.sessionId })
}
