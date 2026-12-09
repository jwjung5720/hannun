package app.hannun.core.domain.rules

import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Progress
import app.hannun.core.domain.model.SessionMode
import java.time.LocalDate
import kotlin.random.Random

const val DEFAULT_SESSION_SIZE = 10

/**
 * @property cards active, published cards only (withdrawn or pending cards are filtered by the content layer).
 * @property seed makes the order of new cards reproducible (ADR-14); a session id hash is typical.
 * @property requestedIds explicit card list for PRACTICE sessions such as "practice missed signs".
 */
data class PlanRequest(
    val mode: SessionMode,
    val filter: CategoryFilter,
    val today: LocalDate,
    val cards: List<Card>,
    val progress: Map<CardId, Progress>,
    val seed: Long,
    val requestedIds: List<CardId>? = null,
    val limit: Int = DEFAULT_SESSION_SIZE,
)

/**
 * Decides which cards a session contains and in which order (PRD 7).
 *
 * - TODAY: due reviews (oldest first, ties by id) followed by new cards in seeded random order.
 * - REVIEW: due reviews only.
 * - PRACTICE: the whole category in catalog order, or exactly the requested ids.
 *
 * The result never contains duplicates, never exceeds the limit and never leaves the category filter.
 */
class SessionPlanner {
    fun plan(request: PlanRequest): List<CardId> {
        require(request.limit >= 1) { "limit must be at least 1" }
        val selected =
            request.cards
                .filter { request.filter.matches(it.category) }
                .distinctBy { it.id }
        val ids =
            when (request.mode) {
                SessionMode.TODAY -> dueIds(selected, request) + newIds(selected, request)
                SessionMode.REVIEW -> dueIds(selected, request)
                SessionMode.PRACTICE -> practiceIds(selected, request)
            }
        return ids.take(request.limit)
    }

    /** Ids come from the catalog card, never from the progress record, so a bad record cannot inject ids. */
    private fun dueIds(
        selected: List<Card>,
        request: PlanRequest,
    ): List<CardId> =
        selected
            .mapNotNull { card ->
                val progress = request.progress[card.id]
                if (progress != null && progress.dueDate <= request.today) card.id to progress.dueDate else null
            }.sortedWith(compareBy<Pair<CardId, LocalDate>> { it.second }.thenBy { it.first.value })
            .map { it.first }

    private fun newIds(
        selected: List<Card>,
        request: PlanRequest,
    ): List<CardId> =
        selected
            .filter { request.progress[it.id] == null }
            .map { it.id }
            .sortedBy { it.value } // canonical order first so the shuffle does not depend on catalog order
            .shuffled(Random(request.seed))

    private fun practiceIds(
        selected: List<Card>,
        request: PlanRequest,
    ): List<CardId> {
        val requested = request.requestedIds ?: return selected.map { it.id }
        val allowed = selected.mapTo(HashSet()) { it.id }
        return requested.distinct().filter { it in allowed }
    }
}
