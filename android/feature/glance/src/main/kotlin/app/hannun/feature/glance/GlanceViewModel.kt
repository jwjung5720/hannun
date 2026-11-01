package app.hannun.feature.glance

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceTrial
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.GlanceRules
import app.hannun.core.domain.usecase.GlanceAnswer
import app.hannun.core.domain.usecase.GlanceTraining
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import app.hannun.core.domain.usecase.GlanceError as DomainGlanceError

/**
 * Glance training: flash a sign, mask it, pick its meaning. The screen owns frame timing and reports
 * the measured exposure; this ViewModel owns phases, plans and records. It never touches card reviews.
 */
class GlanceViewModel(
    private val training: GlanceTraining,
    private val content: ContentRepository,
    private val ids: IdGenerator,
    language: AppLanguage,
    private val scope: CoroutineScope,
    private val sessionSize: Int = 10,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(GlanceState())
    val state: StateFlow<GlanceState> = mutableState
    private var language = language
    private var cards: Map<CardId, LocalizedCard> = emptyMap()
    private var history: List<GlanceTrial> = emptyList()
    private var sessionId = ""
    private var plan: List<CardId> = emptyList()
    private var beforeMs = 0
    private var shownMs = 0
    private var pending: GlanceAnswer? = null
    private var retry: (suspend () -> Unit)? = null

    init {
        launch { load() }
    }

    fun updateLanguage(next: AppLanguage) {
        if (next == language) return
        language = next
        scope.launch { relabel() }
    }

    fun accept(intent: GlanceIntent) {
        val current = state.value
        val round = current.round
        when (intent) {
            GlanceIntent.Start ->
                if (current.available &&
                    !current.busy &&
                    current.error == null &&
                    current.phase in setOf(GlancePhase.INTRO, GlancePhase.SUMMARY)
                ) {
                    startSession()
                }
            GlanceIntent.Shown -> if (current.phase == GlancePhase.LOADING) update { copy(phase = GlancePhase.SHOWING) }
            is GlanceIntent.Hidden ->
                if (current.phase == GlancePhase.SHOWING && round != null) {
                    shownMs = intent.shownMs
                    update { copy(phase = GlancePhase.CHOOSING, choices = choicesFor(round)) }
                }
            GlanceIntent.Interrupted ->
                if (current.phase == GlancePhase.LOADING ||
                    current.phase == GlancePhase.SHOWING
                ) {
                    update { copy(phase = GlancePhase.PAUSED) }
                }
            GlanceIntent.Resumed -> if (current.phase == GlancePhase.PAUSED) update { copy(phase = GlancePhase.LOADING) }
            is GlanceIntent.Choose -> {
                // A failed save keeps its exact answer; only Retry may send it.
                if (current.phase != GlancePhase.CHOOSING || current.busy || pending != null || round == null) return
                if (current.choices.none { it.id == intent.id }) return
                val answer = GlanceAnswer(ids.newId(), sessionId, round.stimulus.cardId, round.exposureMs, shownMs, intent.id)
                pending = answer
                launch { record(answer) }
            }
            GlanceIntent.Next -> if (current.phase == GlancePhase.FEEDBACK && round != null) advance(round.index + 1)
            GlanceIntent.Retry -> retry?.let { action -> if (!current.busy) launch(action) }
            GlanceIntent.Restart ->
                if (current.phase ==
                    GlancePhase.SUMMARY
                ) {
                    update { copy(phase = GlancePhase.INTRO, round = null, verdict = null, summary = null) }
                }
        }
    }

    private fun startSession() {
        sessionId = ids.newId()
        val levels = GlanceRules.levels(history)
        plan = GlanceRules.plan(cards.keys.toList(), levels, sessionId, sessionSize)
        beforeMs = meanLevel()
        advance(0)
    }

    private fun advance(index: Int) {
        val card = plan.getOrNull(index)?.let { cards[it] }
        if (card == null) {
            val session = history.filter { it.sessionId == sessionId }
            update {
                copy(
                    phase = GlancePhase.SUMMARY,
                    round = null,
                    choices = emptyList(),
                    verdict = null,
                    summary = GlanceSummary(session.count { it.correct }, session.size, beforeMs, meanLevel()),
                    sessions = GlanceRules.sessions(history),
                )
            }
            return
        }
        val stimulus = GlanceStimulus(card.card.id, card.card.image, card.card.koreanText)
        update {
            copy(
                phase = GlancePhase.LOADING,
                round = GlanceRound(index, plan.size, stimulus, GlanceRules.level(history, card.card.id)),
                choices = emptyList(),
                verdict = null,
                summary = null,
            )
        }
    }

    private fun meanLevel(): Int =
        plan
            .distinct()
            .map { GlanceRules.level(history, it) }
            .average()
            .takeIf { !it.isNaN() }
            ?.roundToInt() ?: 0

    private suspend fun record(answer: GlanceAnswer) {
        when (val saved = training.record(answer, cards.keys)) {
            is DomainResult.Ok -> {
                pending = null
                clearError()
                history = history + saved.value
                update { copy(phase = GlancePhase.FEEDBACK, verdict = verdictFor(saved.value)) }
            }
            is DomainResult.Err ->
                if (saved.error == DomainGlanceError.STORAGE) {
                    fail(GlanceError.STORAGE) { record(answer) }
                } else {
                    pending = null
                    fail(GlanceError.CONTENT)
                }
        }
    }

    private fun verdictFor(trial: GlanceTrial): GlanceVerdict? {
        val card = cards[trial.cardId] ?: return null
        return GlanceVerdict(
            trial.choice,
            trial.correct,
            card.card.koreanText,
            card.content.translation.meaning,
            card.content.language,
            trial.shownMs,
            GlanceRules.level(history, trial.cardId),
        )
    }

    private fun choicesFor(round: GlanceRound): List<GlanceChoice> =
        GlanceRules.choices(round.stimulus.cardId, cards.keys.toList(), "$sessionId-${round.index}").mapNotNull { id ->
            cards[id]?.let { GlanceChoice(id, it.content.translation.meaning, it.content.language) }
        }

    private suspend fun load() {
        if (!readCards()) {
            update { copy(loading = false, available = false) }
            return
        }
        when (val loaded = training.history()) {
            is DomainResult.Ok -> {
                history = loaded.value
                clearError()
            }
            is DomainResult.Err -> fail(GlanceError.STORAGE) { load() }
        }
        update { copy(loading = false, available = cards.size >= MIN_CARDS && error == null, sessions = GlanceRules.sessions(history)) }
    }

    private suspend fun readCards(): Boolean {
        while (true) {
            val requested = language
            try {
                val loaded = content.catalog(requested).cards.associateBy { it.card.id }
                if (requested != language) continue
                cards = loaded
                return true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (requested != language) continue
                fail(GlanceError.CONTENT) { relabel() }
                return false
            }
        }
    }

    private suspend fun relabel() {
        if (!readCards()) return
        if (state.value.loading || !state.value.available) {
            load()
            return
        }
        if (state.value.error == GlanceError.CONTENT) clearError()
        val current = state.value
        val round = current.round
        update {
            copy(
                choices = if (round != null && current.phase == GlancePhase.CHOOSING) choicesFor(round) else choices,
                verdict =
                    current.verdict?.let { verdict ->
                        history.lastOrNull { it.cardId == round?.stimulus?.cardId }?.let(::verdictFor)
                            ?: verdict
                    },
            )
        }
    }

    private fun launch(action: suspend () -> Unit) {
        update { copy(busy = true) }
        scope.launch {
            try {
                action()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(GlanceError.STORAGE) { load() }
            } finally {
                update { copy(busy = false) }
            }
        }
    }

    private fun fail(
        error: GlanceError,
        again: (suspend () -> Unit)? = null,
    ) {
        retry = again
        update { copy(error = error, canRetry = again != null) }
    }

    private fun clearError() {
        retry = null
        update { copy(error = null, canRetry = false) }
    }

    private inline fun update(change: GlanceState.() -> GlanceState) {
        mutableState.value = state.value.change()
    }

    private companion object {
        const val MIN_CARDS = 4
    }
}
