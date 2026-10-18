package app.hannun.feature.learn

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.LoadError
import app.hannun.core.domain.usecase.LoadSession
import app.hannun.core.domain.usecase.RateCard
import app.hannun.core.domain.usecase.RateCommand
import app.hannun.core.domain.usecase.RateError
import app.hannun.core.domain.usecase.SkipCard
import app.hannun.core.domain.usecase.UndoRating
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

const val ANSWER_STRIP_DURATION_MS = 4_000L

/** The injected scope is confined to the UI dispatcher and is owned by this route ViewModel. */
class LearnViewModel(
    private val sessionId: SessionId,
    private val content: ContentRepository,
    private val language: AppLanguage,
    private val loadSession: LoadSession,
    private val rate: RateCard,
    private val undo: UndoRating,
    private val skip: SkipCard,
    private val ids: IdGenerator,
    private val scope: CoroutineScope,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(LearnState(sessionId))
    val state: StateFlow<LearnState> = mutableState
    private val uiEffects = Channel<LearnEffect>(Channel.UNLIMITED)
    val effects = uiEffects.receiveAsFlow()
    private var reducer: LearnReducer? = null
    private var loadJob: Job? = null
    private var stripJob: Job? = null

    init {
        load()
    }

    @MainThread
    fun load() {
        if (loadJob?.isActive == true || state.value.view != null) return
        mutableState.value = state.value.copy(loading = true, error = null)
        loadJob =
            scope.launch {
                when (val loaded = loadSession(sessionId)) {
                    is DomainResult.Err ->
                        mutableState.value =
                            state.value.copy(
                                loading = false,
                                error = if (loaded.error == LoadError.StorageFailure) LearnError.STORAGE else LearnError.UNAVAILABLE,
                            )
                    is DomainResult.Ok -> {
                        try {
                            val next = LearnReducer(content.cards(language).map { it.toUi() })
                            val initial = next.initial(loaded.value, motion = state.value.motion)
                            if (initial.state.error == LearnError.CONTENT) {
                                mutableState.value = state.value.copy(loading = false, error = LearnError.CONTENT)
                            } else {
                                reducer = next
                                apply(initial)
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            mutableState.value = state.value.copy(loading = false, error = LearnError.CONTENT)
                        }
                    }
                }
            }
    }

    @MainThread
    fun accept(intent: LearnIntent) {
        val current = reducer
        if (current == null) {
            if (intent is LearnIntent.MotionChanged) mutableState.value = state.value.copy(motion = intent.mode)
            if (intent == LearnIntent.LeaveClicked && !state.value.exitRequested) {
                loadJob?.cancel()
                mutableState.value = state.value.copy(exitRequested = true)
                uiEffects.trySend(LearnEffect.NavigateHome)
            }
            return
        }
        apply(current.reduce(state.value, intent))
    }

    private fun apply(transition: LearnTransition) {
        // Publish the lock before launching effects so rapid button/key/swipe inputs cannot overlap.
        mutableState.value = transition.state
        transition.effects.forEach { effect ->
            when (effect) {
                is LearnEffect.Rate ->
                    scope.launch {
                        try {
                            when (val result = rate(RateCommand(sessionId, effect.cardId, effect.rating, EventId(ids.newId())))) {
                                is DomainResult.Ok -> accept(LearnIntent.SaveSucceeded(effect.token, result.value))
                                is DomainResult.Err -> {
                                    if (result.error is RateError.CardMismatch) {
                                        when (val refreshed = loadSession(sessionId)) {
                                            is DomainResult.Ok ->
                                                reducer?.let {
                                                    apply(
                                                        it.refresh(state.value, effect.token, refreshed.value),
                                                    )
                                                }
                                            is DomainResult.Err -> accept(LearnIntent.SaveFailed(effect.token))
                                        }
                                    } else {
                                        accept(LearnIntent.SaveFailed(effect.token))
                                    }
                                }
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            accept(LearnIntent.SaveFailed(effect.token))
                        }
                    }
                is LearnEffect.Undo ->
                    scope.launch {
                        when (val result = undo(sessionId)) {
                            is DomainResult.Ok -> accept(LearnIntent.UndoSucceeded(effect.token, result.value))
                            is DomainResult.Err -> accept(LearnIntent.OperationFailed(effect.token))
                        }
                    }
                is LearnEffect.Skip ->
                    scope.launch {
                        when (val result = skip(sessionId, effect.cardId)) {
                            is DomainResult.Ok -> accept(LearnIntent.SkipSucceeded(effect.token, result.value))
                            is DomainResult.Err -> accept(LearnIntent.OperationFailed(effect.token))
                        }
                    }
                is LearnEffect.StartStripTimer -> {
                    stripJob?.cancel()
                    stripJob =
                        scope.launch {
                            delay(ANSWER_STRIP_DURATION_MS)
                            accept(LearnIntent.StripExpired(effect.token))
                        }
                }
                LearnEffect.CancelStripTimer -> {
                    stripJob?.cancel()
                    stripJob = null
                }
                else -> uiEffects.trySend(effect)
            }
        }
    }
}

private fun LocalizedCard.toUi(): CardUi {
    val text = content.translation
    return CardUi(
        card.id,
        card.category,
        card.koreanText,
        text.meaning,
        card.image,
        card.audio,
        text.context,
        text.phraseKorean,
        text.phraseText,
        text.alt,
        card.focus,
        text.reading,
        text.note,
        card.revision,
    )
}
