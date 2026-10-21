package app.hannun.feature.learn

import androidx.annotation.MainThread
import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.EventId
import app.hannun.core.domain.model.LocalizedCard
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.port.AnalyticsTracker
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
import app.hannun.core.domain.usecase.reportAnalytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

const val ANSWER_STRIP_DURATION_MS = 4_000L

/** The injected scope is confined to the UI dispatcher and is owned by this route ViewModel. */
class LearnViewModel(
    private val sessionId: SessionId,
    private val content: ContentRepository,
    language: AppLanguage,
    private val loadSession: LoadSession,
    private val rate: RateCard,
    private val undo: UndoRating,
    private val skip: SkipCard,
    private val ids: IdGenerator,
    private val scope: CoroutineScope,
    private val answerStripDurationMillis: () -> Long = { ANSWER_STRIP_DURATION_MS },
    private val analytics: AnalyticsTracker? = null,
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(LearnState(sessionId))
    val state: StateFlow<LearnState> = mutableState
    private val uiEffects = Channel<LearnEffect>(Channel.UNLIMITED)
    val effects = uiEffects.receiveAsFlow()
    private var reducer: LearnReducer? = null
    private var loadJob: Job? = null
    private var stripJob: Job? = null
    private var language = language
    private var renderedLanguage: AppLanguage? = null
    private var localeJob: Job? = null
    private var packVersion: String? = null
    private var contentJob: Job? = null
    private var refreshRequested = false
    private var refreshGeneration = 0L
    private var ratingInput = "button"

    private fun report(
        name: String,
        properties: Map<String, String>,
    ) {
        scope.reportAnalytics(analytics, AnalyticsEvent(name, language, properties + ("session_id" to sessionId.value)))
    }

    init {
        load()
    }

    @MainThread
    fun load() {
        if (state.value.view != null) {
            if (refreshRequested) refreshWhenIdle() else updateLanguage(language)
            return
        }
        if (loadJob?.isActive == true) return
        mutableState.value = state.value.copy(loading = true, error = null)
        loadJob =
            scope.launch {
                try {
                    val available =
                        loadCatalog(AppLanguage.EN)
                            .cards
                            .map { it.card.id }
                            .toSet()
                    when (val loaded = loadSession(sessionId, available)) {
                        is DomainResult.Err ->
                            mutableState.value =
                                state.value.copy(
                                    loading = false,
                                    error = if (loaded.error == LoadError.StorageFailure) LearnError.STORAGE else LearnError.UNAVAILABLE,
                                )
                        is DomainResult.Ok -> {
                            try {
                                packVersion = loaded.value.session.packVersion
                                val next = LearnReducer(loadCurrentCatalog())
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
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    mutableState.value = state.value.copy(loading = false, error = LearnError.CONTENT)
                }
            }
    }

    /** Replace presentation only: an in-flight save, its animation barrier and undo token remain owned by this model. */
    @MainThread
    fun updateLanguage(next: AppLanguage) {
        if (next == language && (renderedLanguage == next || localeJob?.isActive == true)) return
        language = next
        if (state.value.view == null) return
        if (contentJob?.isActive == true) return
        localeJob?.cancel()
        mutableState.value = state.value.copy(localizing = true, localeReady = false)
        localeJob =
            scope.launch {
                try {
                    val cards = loadCurrentCatalog()
                    val catalog = cards.associateBy { it.id }
                    val current = state.value

                    fun translated(card: CardUi): CardUi = requireNotNull(catalog[card.id])
                    val translated =
                        current.copy(
                            front = current.front?.let(::translated),
                            stack = CardQueue(current.stack.map(::translated)),
                            strip = current.strip?.let { it.copy(card = translated(it.card)) },
                            localizing = refreshRequested,
                            localeReady = true,
                            error = if (current.error == LearnError.CONTENT) null else current.error,
                        )
                    reducer = LearnReducer(cards)
                    mutableState.value = translated
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    renderedLanguage = null
                    mutableState.value =
                        state.value.copy(localizing = false, localeReady = false, error = state.value.error ?: LearnError.CONTENT)
                }
            }
        localeJob?.invokeOnCompletion { cause ->
            if (cause == null && state.value.localeReady) scope.launch { refreshWhenIdle() }
        }
    }

    /** Reconcile availability only after both the durable save and its animation have finished. */
    @MainThread
    fun refreshContent() {
        refreshRequested = true
        refreshGeneration++
        refreshWhenIdle()
    }

    private fun refreshWhenIdle() {
        val current = state.value
        if (!refreshRequested ||
            current.view == null ||
            current.exitRequested ||
            current.phase != LearnPhase.Idle ||
            current.operation != null ||
            localeJob?.isActive == true ||
            contentJob?.isActive == true
        ) {
            return
        }
        val generation = refreshGeneration
        mutableState.value = current.copy(localizing = true, localeReady = false)
        contentJob =
            scope.launch {
                try {
                    val available =
                        loadCatalog(AppLanguage.EN)
                            .cards
                            .map { it.card.id }
                            .toSet()
                    when (val loaded = loadSession(sessionId, available)) {
                        is DomainResult.Err -> {
                            mutableState.value =
                                state.value.copy(
                                    localizing = false,
                                    error = if (loaded.error == LoadError.StorageFailure) LearnError.STORAGE else LearnError.UNAVAILABLE,
                                )
                        }
                        is DomainResult.Ok -> {
                            packVersion = loaded.value.session.packVersion
                            val cards = loadCurrentCatalog()
                            val next = LearnReducer(cards)
                            val initial = next.initial(loaded.value, motion = state.value.motion)
                            check(initial.state.error != LearnError.CONTENT)
                            val latest = state.value
                            val sameFront = latest.front?.id == initial.state.front?.id
                            val retryRelevant =
                                sameFront && (latest.retry != LearnRetry.Undo || loaded.value.session.undoableEventId != null)
                            val catalog = cards.associateBy { it.id }
                            val strip =
                                latest.strip?.takeIf { it.card.id in available }?.let {
                                    it.copy(card = requireNotNull(catalog[it.card.id]))
                                }
                            if (strip == null) stripJob?.cancel()
                            refreshRequested = generation != refreshGeneration
                            reducer = next
                            apply(
                                initial.copy(
                                    state =
                                        initial.state.copy(
                                            token = latest.token,
                                            strip = strip,
                                            undoAvailable = latest.undoAvailable && loaded.value.session.undoableEventId != null,
                                            imageError = sameFront && latest.imageError,
                                            retry = latest.retry.takeIf { retryRelevant },
                                            error =
                                                initial.state.error ?: latest.error.takeIf {
                                                    retryRelevant && it != LearnError.CONTENT
                                                },
                                            localizing = refreshRequested,
                                            localeReady = true,
                                        ),
                                ),
                            )
                        }
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    renderedLanguage = null
                    mutableState.value = state.value.copy(localizing = false, localeReady = false, error = LearnError.CONTENT)
                }
            }
        contentJob?.invokeOnCompletion { cause ->
            if (cause == null && state.value.localeReady) scope.launch { refreshWhenIdle() }
        }
    }

    private suspend fun loadCurrentCatalog(): List<CardUi> {
        while (true) {
            val requested = language
            val cards = loadCatalog(requested, packVersion).cards.map { it.toUi() }
            coroutineContext.ensureActive()
            if (requested == language) {
                renderedLanguage = requested
                return cards
            }
        }
    }

    private suspend fun loadCatalog(
        requested: AppLanguage,
        version: String? = null,
    ): app.hannun.core.domain.model.ContentCatalog {
        try {
            return content.catalog(requested, version)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            scope.reportAnalytics(
                analytics,
                AnalyticsEvent(
                    "content_error",
                    language,
                    mapOf(
                        "pack_version" to (packVersion ?: "unknown"),
                        "error_code" to "CONTENT",
                    ),
                ),
            )
            throw failure
        }
    }

    @MainThread
    fun accept(intent: LearnIntent) {
        if ((refreshRequested || state.value.localizing || !state.value.localeReady) &&
            (
                intent is LearnIntent.Commit ||
                    intent == LearnIntent.UndoClicked ||
                    intent == LearnIntent.SkipCard ||
                    intent == LearnIntent.RetryFailed
            )
        ) {
            return
        }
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
        val transition = current.reduce(state.value, intent)
        if (intent is LearnIntent.Commit &&
            transition.effects.any { it is LearnEffect.Rate }
        ) {
            ratingInput = intent.source.name.lowercase(java.util.Locale.ROOT)
        }
        apply(transition)
    }

    private fun apply(transition: LearnTransition) {
        // Publish the lock before launching effects so rapid button/key/swipe inputs cannot overlap.
        val next = transition.state
        mutableState.value =
            if (!next.localeReady && !next.localizing && next.error == null) next.copy(error = LearnError.CONTENT) else next
        transition.effects.forEach { effect ->
            when (effect) {
                is LearnEffect.Rate ->
                    scope.launch {
                        try {
                            when (val result = rate(RateCommand(sessionId, effect.cardId, effect.rating, EventId(ids.newId())))) {
                                is DomainResult.Ok -> {
                                    report(
                                        "card_rated",
                                        mapOf(
                                            "event_id" to result.value.event.id.value,
                                            "card_id" to effect.cardId.value,
                                            "direction" to effect.rating.name,
                                            "input" to ratingInput,
                                        ),
                                    )
                                    accept(LearnIntent.SaveSucceeded(effect.token, result.value))
                                }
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
                        val undone =
                            state.value.view
                                ?.session
                                ?.undoableEventId
                        when (val result = undo(sessionId)) {
                            is DomainResult.Ok -> {
                                undone?.let { report("rating_undone", mapOf("event_id" to it.value)) }
                                accept(LearnIntent.UndoSucceeded(effect.token, result.value))
                            }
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
                            delay(answerStripDurationMillis().coerceAtLeast(ANSWER_STRIP_DURATION_MS))
                            accept(LearnIntent.StripExpired(effect.token))
                        }
                }
                LearnEffect.CancelStripTimer -> {
                    stripJob?.cancel()
                    stripJob = null
                }
                else -> {
                    if (effect ==
                        LearnEffect.ShowHint
                    ) {
                        state.value.front?.let { report("card_tapped_hint", mapOf("card_id" to it.id.value)) }
                    }
                    if (effect is LearnEffect.OpenPhrase) {
                        report(
                            "answer_strip_action",
                            mapOf(
                                "card_id" to effect.cardId.value,
                                "action" to "phrase",
                            ),
                        )
                    }
                    uiEffects.trySend(effect)
                }
            }
        }
        refreshWhenIdle()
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
        content.language,
        content.fellBack,
        text.status != app.hannun.core.domain.model.PublicationStatus.PUBLISHED,
    )
}
