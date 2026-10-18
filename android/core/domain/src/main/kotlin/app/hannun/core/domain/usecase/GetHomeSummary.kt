package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.PlanRequest
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.rules.SessionRules

data class HomeSummary(
    val todayCount: Int,
    val reviewDue: Int,
    val practiceCount: Int,
    val explored: Int,
    val total: Int,
    val resume: SessionView?,
    val availableCategories: Set<Category> = emptySet(),
) {
    val coverMode: SessionMode get() = if (todayCount > 0) SessionMode.TODAY else SessionMode.PRACTICE
}

/** One atomic snapshot; cards are the published, non-withdrawn catalog for the current language. */
class GetHomeSummary(
    private val store: LearningStore,
    private val planner: SessionPlanner,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(
        cards: List<Card>,
        filter: CategoryFilter,
    ): DomainResult<HomeSummary, LoadError> =
        guardStorage(LoadError.StorageFailure) {
            store.transaction { tx ->
                val catalog = cards.distinctBy { it.id }
                val progress = tx.allProgress()
                val request = PlanRequest(SessionMode.TODAY, filter, time.today(), catalog, progress, seed = 0L)
                val open = tx.openSession()?.takeIf { it.status == SessionStatus.ACTIVE }
                DomainResult.Ok(
                    HomeSummary(
                        todayCount = planner.plan(request).size,
                        reviewDue = planner.plan(request.copy(mode = SessionMode.REVIEW, limit = Int.MAX_VALUE)).size,
                        practiceCount = catalog.count { filter.matches(it.category) },
                        explored = catalog.count { it.id in progress },
                        total = catalog.size,
                        resume = open?.let { SessionRules.view(it, tx.events(it.id)) },
                        availableCategories = catalog.mapTo(HashSet()) { it.category },
                    ),
                )
            }
        }
}
