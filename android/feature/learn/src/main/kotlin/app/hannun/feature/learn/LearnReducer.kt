package app.hannun.feature.learn

import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.usecase.RatingOutcome

/** Pure state transitions; persistence, clocks, timers and animations are effects of the host. */
class LearnReducer(
    cards: List<CardUi>,
) {
    private val catalog = cards.associateBy { it.id }

    fun initial(
        view: SessionView,
        motion: MotionMode = MotionMode.FULL,
    ): LearnTransition {
        val state = present(LearnState(view.session.id, motion = motion), view)
        return when (view.session.status) {
            SessionStatus.ACTIVE -> LearnTransition(state)
            SessionStatus.RESULT_PENDING ->
                LearnTransition(
                    state.copy(exitRequested = true),
                    listOf(LearnEffect.NavigateToResult(view.session.id)),
                )
            else -> LearnTransition(state.copy(front = null, stack = CardQueue(), error = LearnError.UNAVAILABLE))
        }
    }

    fun reduce(
        state: LearnState,
        intent: LearnIntent,
    ): LearnTransition {
        if (state.exitRequested) return LearnTransition(state)
        val phase = state.phase
        when (intent) {
            is LearnIntent.StripExpired -> return LearnTransition(
                if (state.strip?.token ==
                    intent.token
                ) {
                    state.copy(strip = null)
                } else {
                    state
                },
            )
            LearnIntent.Backgrounded -> return LearnTransition(state, listOf(LearnEffect.StopAudio))
            is LearnIntent.MotionChanged -> return motion(state, intent.mode)
            is LearnIntent.ImageFailed -> return LearnTransition(
                if (state.front?.id ==
                    intent.cardId
                ) {
                    state.copy(imageError = true)
                } else {
                    state
                },
            )
            is LearnIntent.ImageLoaded -> return LearnTransition(
                if (state.front?.id ==
                    intent.cardId
                ) {
                    state.copy(imageError = false)
                } else {
                    state
                },
            )
            is LearnIntent.SaveSucceeded -> {
                if (phase is LearnPhase.Committing && phase.token == intent.token && !phase.saved) {
                    return if (phase.flightDone) {
                        advance(state, intent.outcome, phase)
                    } else {
                        LearnTransition(state.copy(phase = phase.copy(outcome = intent.outcome)))
                    }
                }
            }
            is LearnIntent.FlightFinished -> {
                if (phase is LearnPhase.Committing && phase.token == intent.token && !phase.flightDone) {
                    val saved = phase.outcome
                    return if (saved != null) {
                        advance(state, saved, phase)
                    } else {
                        LearnTransition(state.copy(phase = phase.copy(flightDone = true)))
                    }
                }
            }
            is LearnIntent.SaveFailed -> {
                if (phase is LearnPhase.Committing && phase.token == intent.token && !phase.saved) {
                    return LearnTransition(
                        state.copy(
                            phase = LearnPhase.Returning(intent.token),
                            error = LearnError.STORAGE,
                            retry = LearnRetry.Rate(phase.direction),
                        ),
                        listOf(LearnEffect.Return(intent.token, state.motion)),
                    )
                }
            }
            is LearnIntent.ReturnFinished -> {
                if (phase is LearnPhase.Returning &&
                    phase.token == intent.token
                ) {
                    return LearnTransition(state.copy(phase = LearnPhase.Idle))
                }
            }
            is LearnIntent.UndoSucceeded -> {
                if (state.operation == PendingOperation(OperationKind.UNDO, intent.token)) {
                    return LearnTransition(
                        present(state, intent.outcome.view).copy(strip = null, undoAvailable = false),
                        listOf(LearnEffect.CancelStripTimer, LearnEffect.StopAudio),
                    )
                }
            }
            is LearnIntent.SkipSucceeded -> {
                if (state.operation == PendingOperation(OperationKind.SKIP, intent.token)) {
                    val end = endEffects(intent.outcome.view)
                    val updated = present(state, intent.outcome.view).copy(strip = null, exitRequested = end.isNotEmpty())
                    return LearnTransition(updated, listOf(LearnEffect.CancelStripTimer) + end)
                }
            }
            is LearnIntent.OperationFailed -> {
                if (state.operation?.token == intent.token) {
                    val retry = if (state.operation.kind == OperationKind.UNDO) LearnRetry.Undo else LearnRetry.Skip
                    return LearnTransition(state.copy(operation = null, error = LearnError.STORAGE, retry = retry))
                }
            }
            else -> Unit
        }
        if (phase != LearnPhase.Idle || state.operation != null || state.loading) return LearnTransition(state)
        val front = state.front
        return when (intent) {
            LearnIntent.RetryFailed -> {
                val action = state.retry ?: return LearnTransition(state)
                val next = state.copy(error = null, retry = null)
                when (action) {
                    is LearnRetry.Rate -> reduce(next, LearnIntent.Commit(action.direction, CommitSource.BUTTON))
                    LearnRetry.Undo -> reduce(next, LearnIntent.UndoClicked)
                    LearnRetry.Skip -> reduce(next, LearnIntent.SkipCard)
                }
            }
            LearnIntent.CardTapped ->
                if (front != null && !state.imageError) {
                    LearnTransition(state, listOf(LearnEffect.Nudge, LearnEffect.ShowHint))
                } else {
                    LearnTransition(state)
                }
            is LearnIntent.Commit ->
                if (front != null && !state.imageError) {
                    val token = state.token + 1
                    LearnTransition(
                        state.copy(phase = LearnPhase.Committing(token, intent.direction), token = token, error = null, retry = null),
                        listOf(
                            LearnEffect.StopAudio,
                            LearnEffect.CommitHaptic,
                            LearnEffect.Rate(token, front.id, intent.direction),
                            LearnEffect.Fly(token, intent.direction, state.motion),
                        ),
                    )
                } else {
                    LearnTransition(state)
                }
            LearnIntent.UndoClicked ->
                if (state.undoAvailable) {
                    val token = state.token + 1
                    LearnTransition(
                        state.copy(token = token, operation = PendingOperation(OperationKind.UNDO, token), error = null, retry = null),
                        listOf(LearnEffect.StopAudio, LearnEffect.Undo(token)),
                    )
                } else {
                    LearnTransition(state)
                }
            LearnIntent.SkipCard ->
                if (front != null && state.imageError) {
                    val token = state.token + 1
                    LearnTransition(
                        state.copy(token = token, operation = PendingOperation(OperationKind.SKIP, token), error = null, retry = null),
                        listOf(LearnEffect.StopAudio, LearnEffect.Skip(token, front.id)),
                    )
                } else {
                    LearnTransition(state)
                }
            LearnIntent.RetryImage ->
                if (front != null &&
                    state.imageError
                ) {
                    LearnTransition(state, listOf(LearnEffect.ReloadImage(front.id)))
                } else {
                    LearnTransition(state)
                }
            LearnIntent.ListenClicked ->
                if (front != null &&
                    !state.imageError
                ) {
                    LearnTransition(state, listOf(LearnEffect.PlayAudio(front.id)))
                } else {
                    LearnTransition(state)
                }
            LearnIntent.ZoomClicked ->
                if (front != null &&
                    !state.imageError
                ) {
                    LearnTransition(state, listOf(LearnEffect.StopAudio, LearnEffect.OpenZoom(front.id)))
                } else {
                    LearnTransition(state)
                }
            LearnIntent.ReportClicked ->
                if (front !=
                    null
                ) {
                    LearnTransition(state, listOf(LearnEffect.StopAudio, LearnEffect.OpenReport(front.id)))
                } else {
                    LearnTransition(state)
                }
            LearnIntent.StripListenClicked ->
                state.strip?.let { LearnTransition(state, listOf(LearnEffect.PlayAudio(it.card.id))) }
                    ?: LearnTransition(state)
            LearnIntent.StripPhraseClicked ->
                state.strip?.let { LearnTransition(state, listOf(LearnEffect.StopAudio, LearnEffect.OpenPhrase(it.card.id))) }
                    ?: LearnTransition(state)
            LearnIntent.LeaveClicked -> LearnTransition(state, listOf(LearnEffect.StopAudio, LearnEffect.ConfirmLeave))
            LearnIntent.LeaveConfirmed ->
                LearnTransition(
                    state.copy(strip = null, undoAvailable = false, exitRequested = true),
                    listOf(LearnEffect.CancelStripTimer, LearnEffect.StopAudio, LearnEffect.NavigateHome),
                )
            else -> LearnTransition(state)
        }
    }

    /** Reconcile a stale screen without reusing attempt tokens or exposing an unrelated answer. */
    fun refresh(
        state: LearnState,
        token: Long,
        view: SessionView,
    ): LearnTransition {
        val phase = state.phase
        if (phase !is LearnPhase.Committing || phase.token != token) return LearnTransition(state)
        val next = initial(view, state.motion)
        return LearnTransition(
            next.state.copy(token = state.token),
            listOf(LearnEffect.CancelStripTimer, LearnEffect.StopAudio) + next.effects,
        )
    }

    private fun advance(
        state: LearnState,
        outcome: RatingOutcome,
        phase: LearnPhase.Committing,
    ): LearnTransition {
        val previous = catalog.getValue(outcome.event.cardId)
        val updated = present(state, outcome.view).copy(undoAvailable = true)
        return if (outcome.view.remainingCount == 0) {
            LearnTransition(
                updated.copy(strip = null, exitRequested = true),
                listOf(LearnEffect.CancelStripTimer, LearnEffect.LastAnswer(previous)) + endEffects(outcome.view),
            )
        } else {
            LearnTransition(
                updated.copy(strip = AnswerStrip(previous, phase.direction, phase.token)),
                listOf(LearnEffect.StartStripTimer(phase.token)),
            )
        }
    }

    private fun present(
        state: LearnState,
        view: SessionView,
    ): LearnState {
        val cursor = view.cursorCard
        val front = catalog[cursor]
        val upcoming =
            if (cursor == null) {
                emptyList()
            } else {
                view.session.orderedCardIds
                    .drop(
                        view.session.orderedCardIds.indexOf(cursor) + 1,
                    ).filter { it !in view.session.skippedCardIds }
                    .take(2)
                    .mapNotNull { catalog[it] }
            }
        return state.copy(
            view = view,
            loading = false,
            front = front,
            stack = CardQueue(upcoming),
            phase = LearnPhase.Idle,
            operation = null,
            retry = null,
            imageError = false,
            error = if (cursor != null && front == null) LearnError.CONTENT else null,
        )
    }

    private fun endEffects(view: SessionView): List<LearnEffect> =
        when (view.session.status) {
            SessionStatus.RESULT_PENDING -> listOf(LearnEffect.NavigateToResult(view.session.id))
            SessionStatus.UNAVAILABLE -> listOf(LearnEffect.NoCards, LearnEffect.NavigateHome)
            else -> emptyList()
        }

    private fun motion(
        state: LearnState,
        mode: MotionMode,
    ): LearnTransition {
        val effect =
            if (mode == MotionMode.REDUCED && state.motion != mode) {
                when (val phase = state.phase) {
                    is LearnPhase.Committing -> listOf(LearnEffect.Fly(phase.token, phase.direction, mode))
                    is LearnPhase.Returning -> listOf(LearnEffect.Return(phase.token, mode))
                    LearnPhase.Idle -> emptyList()
                }
            } else {
                emptyList()
            }
        return LearnTransition(state.copy(motion = mode), effect)
    }
}
