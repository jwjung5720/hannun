package app.hannun.feature.result

import androidx.lifecycle.ViewModel
import app.hannun.core.domain.model.AnalyticsEvent
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.port.AnalyticsTracker
import app.hannun.core.domain.port.ContentRepository
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.usecase.FinalizeError
import app.hannun.core.domain.usecase.FinalizeSession
import app.hannun.core.domain.usecase.GetSessionResult
import app.hannun.core.domain.usecase.ResultError
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.core.domain.usecase.StartCommand
import app.hannun.core.domain.usecase.StartError
import app.hannun.core.domain.usecase.StartSession
import app.hannun.core.domain.usecase.UndoError
import app.hannun.core.domain.usecase.UndoRating
import app.hannun.core.domain.usecase.completedAnalytics
import app.hannun.core.domain.usecase.reportAnalytics
import app.hannun.core.domain.usecase.startedAnalytics
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

enum class ResultUiError { STORAGE, CONTENT, UNAVAILABLE }

enum class ResultIntent { Home, Next, PracticeMissed, Undo, Retry }

sealed interface ResultEffect {
    data object Home : ResultEffect

    data class Learn(
        val id: SessionId,
    ) : ResultEffect
}

data class ResultState(
    val summary: SessionResult? = null,
    val busy: Boolean = false,
    val navigating: Boolean = false,
    val error: ResultUiError? = null,
)

class ResultViewModel(
    private val id: SessionId,
    private val content: ContentRepository,
    private val language: AppLanguage,
    private val result: GetSessionResult,
    private val finalize: FinalizeSession,
    private val undo: UndoRating,
    private val start: StartSession,
    private val scope: CoroutineScope,
    private val analytics: AnalyticsTracker? = null,
    private val telemetryLanguage: () -> AppLanguage = { language },
) : ViewModel(scope) {
    private val mutableState = MutableStateFlow(ResultState())
    val state: StateFlow<ResultState> = mutableState
    private val navigation = Channel<ResultEffect>(Channel.BUFFERED)
    val effects = navigation.receiveAsFlow()
    private var cards = emptyList<Card>()
    private var version = ""
    private var retryIntent: ResultIntent? = null

    init {
        accept(ResultIntent.Retry)
    }

    fun accept(intent: ResultIntent) {
        if (state.value.busy || state.value.navigating) return
        val action = if (intent == ResultIntent.Retry) retryIntent ?: intent else intent
        val summary = state.value.summary
        if (action == ResultIntent.Undo && summary?.view?.session?.undoableEventId == null) return
        if (action == ResultIntent.Next && (summary?.nextCount ?: 0) == 0) return
        if (action == ResultIntent.PracticeMissed && summary?.missedCardIds.isNullOrEmpty()) return
        retryIntent = null
        mutableState.value = state.value.copy(busy = true, error = null)
        scope.launch {
            try {
                when (action) {
                    ResultIntent.Retry -> reload()
                    ResultIntent.Home ->
                        when (val finished = finalize(id)) {
                            is DomainResult.Ok -> {
                                if (finished.value.newlyCompleted) {
                                    scope.reportAnalytics(
                                        analytics,
                                        finished.value.session.completedAnalytics(
                                            telemetryLanguage(),
                                            summary?.view?.completedCount ?: 0,
                                        ),
                                    )
                                }
                                navigate(ResultEffect.Home)
                            }
                            is DomainResult.Err ->
                                if (finished.error == FinalizeError.StorageFailure) {
                                    fail(ResultUiError.STORAGE, action)
                                } else {
                                    navigate(ResultEffect.Home)
                                }
                        }
                    ResultIntent.Undo ->
                        when (val undone = undo(id)) {
                            is DomainResult.Ok -> {
                                summary?.view?.session?.undoableEventId?.let { event ->
                                    scope.reportAnalytics(
                                        analytics,
                                        AnalyticsEvent(
                                            "rating_undone",
                                            telemetryLanguage(),
                                            mapOf(
                                                "event_id" to event.value,
                                                "session_id" to id.value,
                                            ),
                                        ),
                                    )
                                }
                                navigate(ResultEffect.Learn(id))
                            }
                            is DomainResult.Err -> {
                                if (undone.error == UndoError.StorageFailure) {
                                    fail(ResultUiError.STORAGE, action)
                                } else {
                                    reload()
                                    fail(ResultUiError.UNAVAILABLE)
                                }
                            }
                        }
                    ResultIntent.Next, ResultIntent.PracticeMissed -> {
                        val previous = requireNotNull(summary)
                        val missed = action == ResultIntent.PracticeMissed
                        when (
                            val started =
                                start(
                                    StartCommand(
                                        if (missed) SessionMode.PRACTICE else previous.view.session.mode,
                                        previous.view.session.filter,
                                        cards,
                                        if (missed) previous.missedCardIds else null,
                                        version,
                                        false,
                                    ),
                                )
                        ) {
                            is DomainResult.Ok -> {
                                if (started.value.completedPrevious == previous.view.session.id) {
                                    scope.reportAnalytics(
                                        analytics,
                                        previous.view.session
                                            .copy(
                                                completedAt = started.value.session.startedAt,
                                            ).completedAnalytics(telemetryLanguage(), previous.view.completedCount),
                                    )
                                }
                                scope.reportAnalytics(analytics, started.value.session.startedAnalytics(telemetryLanguage()))
                                navigate(ResultEffect.Learn(started.value.session.id))
                            }
                            is DomainResult.Err ->
                                fail(
                                    if (started.error ==
                                        StartError.StorageFailure
                                    ) {
                                        ResultUiError.STORAGE
                                    } else {
                                        ResultUiError.UNAVAILABLE
                                    },
                                    if (started.error == StartError.StorageFailure) action else null,
                                )
                        }
                    }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                fail(ResultUiError.STORAGE, action)
            } finally {
                mutableState.value = state.value.copy(busy = false)
            }
        }
    }

    private suspend fun reload() {
        try {
            val catalog = content.catalog(language)
            cards = catalog.cards.map { Card(it.card.id, it.card.category) }
            version = catalog.version
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            fail(ResultUiError.CONTENT)
            return
        }
        when (val loaded = result(id, cards)) {
            is DomainResult.Ok -> mutableState.value = state.value.copy(summary = loaded.value)
            is DomainResult.Err -> {
                if (loaded.error != ResultError.StorageFailure) {
                    mutableState.value = state.value.copy(summary = null)
                }
                fail(
                    if (loaded.error ==
                        ResultError.StorageFailure
                    ) {
                        ResultUiError.STORAGE
                    } else {
                        ResultUiError.UNAVAILABLE
                    },
                )
            }
        }
    }

    private fun fail(
        error: ResultUiError,
        retry: ResultIntent? = null,
    ) {
        retryIntent = retry
        mutableState.value = state.value.copy(error = error)
    }

    private suspend fun navigate(effect: ResultEffect) {
        mutableState.value = state.value.copy(navigating = true)
        navigation.send(effect)
    }
}
