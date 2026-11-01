package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.port.GlanceStore
import app.hannun.core.domain.result.DomainResult
import kotlinx.coroutines.CancellationException

enum class GlanceError { STORAGE, INVALID }

/** [id] is chosen once per answer so a retry after an uncertain failure cannot duplicate it. */
data class GlanceAnswer(
    val id: String,
    val sessionId: String,
    val cardId: CardId,
    val exposureMs: Int,
    val shownMs: Int,
    val choice: CardId,
)

/** Glance training is separate from card reviews: it never changes ratings or review dates. */
class GlanceTraining(
    private val store: GlanceStore,
    private val time: CurrentTime,
) {
    suspend fun history(): DomainResult<List<GlanceTrial>, GlanceError> =
        guardStorage(GlanceError.STORAGE) { DomainResult.Ok(store.trials()) }

    suspend fun record(
        answer: GlanceAnswer,
        available: Set<CardId>,
    ): DomainResult<GlanceTrial, GlanceError> {
        val trial =
            try {
                require(answer.cardId in available && answer.choice in available)
                GlanceTrial(
                    answer.id,
                    answer.sessionId,
                    answer.cardId,
                    answer.exposureMs,
                    answer.shownMs.coerceIn(0, GlanceTrial.GLANCE_MAX_SHOWN_MS),
                    answer.choice,
                    time.now(),
                )
            } catch (_: IllegalArgumentException) {
                return DomainResult.Err(GlanceError.INVALID)
            }
        return guardStorage(GlanceError.STORAGE) {
            try {
                store.insert(trial)
                DomainResult.Ok(trial)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                // The earlier attempt may have committed before reporting a failure.
                store.trials().firstOrNull { it.id == trial.id }?.let { DomainResult.Ok(it) } ?: throw failure
            }
        }
    }
}
