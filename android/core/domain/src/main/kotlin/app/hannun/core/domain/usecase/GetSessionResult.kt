package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.PlanRequest
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.rules.SessionRules

data class SessionResult(
    val view: SessionView,
    val nextCount: Int,
    val missedCardIds: List<CardId>,
)

enum class ResultError { NotFound, NotReady, StorageFailure }

/** Counts and next-session availability come from the same durable snapshot and existing planner. */
class GetSessionResult(
    private val store: LearningStore,
    private val planner: SessionPlanner,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(
        id: SessionId,
        cards: List<Card>,
    ): DomainResult<SessionResult, ResultError> =
        guardStorage(ResultError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(id) ?: return@transaction DomainResult.Err(ResultError.NotFound)
                if (session.status !in setOf(SessionStatus.RESULT_PENDING, SessionStatus.COMPLETED)) {
                    return@transaction DomainResult.Err(ResultError.NotReady)
                }
                val view = SessionRules.view(session, tx.events(id))
                val next = planner.plan(PlanRequest(session.mode, session.filter, time.today(), cards, tx.allProgress(), seed = 0L))
                val available = cards.filter { session.filter.matches(it.category) }.mapTo(HashSet()) { it.id }
                DomainResult.Ok(SessionResult(view, next.size, view.missedCardIds.filter { it in available }))
            }
        }
}
