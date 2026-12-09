package app.hannun.core.domain.usecase

import app.hannun.core.domain.CurrentTime
import app.hannun.core.domain.model.Card
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.CategoryFilter
import app.hannun.core.domain.model.Session
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.port.IdGenerator
import app.hannun.core.domain.port.LearningStore
import app.hannun.core.domain.port.LearningTransaction
import app.hannun.core.domain.result.DomainResult
import app.hannun.core.domain.rules.PlanRequest
import app.hannun.core.domain.rules.SessionPlanner
import app.hannun.core.domain.rules.SessionRules

// ---- Start -------------------------------------------------------------------------------------

/**
 * @property cards the active, published catalog (the content layer removes withdrawn cards).
 * @property replaceActive true when the user confirmed "Start new" over an unfinished session.
 */
data class StartCommand(
    val mode: SessionMode,
    val filter: CategoryFilter,
    val cards: List<Card>,
    val requestedIds: List<CardId>?,
    val packVersion: String,
    val replaceActive: Boolean,
)

/**
 * @property completedPrevious a result-pending session this start completed implicitly; the caller must
 * record its completion (analytics) because [FinalizeSession] will now report `newlyCompleted = false`.
 * @property abandonedPrevious an unfinished session replaced by this one.
 */
data class StartOutcome(
    val session: Session,
    val completedPrevious: SessionId?,
    val abandonedPrevious: SessionId?,
)

sealed interface StartError {
    data object NothingToStudy : StartError

    /** An unfinished session exists and the caller did not confirm replacing it. */
    data class ActiveSessionExists(
        val sessionId: SessionId,
    ) : StartError

    data object StorageFailure : StartError
}

class StartSession(
    private val store: LearningStore,
    private val planner: SessionPlanner,
    private val ids: IdGenerator,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(command: StartCommand): DomainResult<StartOutcome, StartError> =
        guardStorage(StartError.StorageFailure) {
            store.transaction { tx ->
                val stamp = time.stamp()
                val id = SessionId(ids.newId())
                val open = tx.openSession()
                if (open != null && open.status == SessionStatus.ACTIVE && !command.replaceActive) {
                    return@transaction DomainResult.Err(StartError.ActiveSessionExists(open.id))
                }
                // Plan first: when nothing is available the existing session must stay untouched.
                val plan =
                    planner.plan(
                        PlanRequest(
                            mode = command.mode,
                            filter = command.filter,
                            today = stamp.today,
                            cards = command.cards,
                            progress = tx.allProgress(),
                            seed = id.value.hashCode().toLong(),
                            requestedIds = command.requestedIds,
                        ),
                    )
                if (plan.isEmpty()) return@transaction DomainResult.Err(StartError.NothingToStudy)

                when (open?.status) {
                    SessionStatus.RESULT_PENDING ->
                        tx.saveSession(open.copy(status = SessionStatus.COMPLETED, undoableEventId = null, completedAt = stamp.now))
                    SessionStatus.ACTIVE ->
                        tx.saveSession(open.copy(status = SessionStatus.ABANDONED, undoableEventId = null))
                    else -> Unit
                }
                val session =
                    Session(
                        id = id,
                        packVersion = command.packVersion,
                        mode = command.mode,
                        filter = command.filter,
                        orderedCardIds = plan,
                        skippedCardIds = emptySet(),
                        status = SessionStatus.ACTIVE,
                        undoableEventId = null,
                        startedAt = stamp.now,
                        completedAt = null,
                    )
                tx.saveSession(session)
                DomainResult.Ok(
                    StartOutcome(
                        session = session,
                        completedPrevious = open?.takeIf { it.status == SessionStatus.RESULT_PENDING }?.id,
                        abandonedPrevious = open?.takeIf { it.status == SessionStatus.ACTIVE }?.id,
                    ),
                )
            }
        }
}

// ---- Finalize / abandon / resume / recover -----------------------------------------------------

data class FinalizeOutcome(
    val session: Session,
    /** True only for the call that actually completed the session; use it to emit one analytics event. */
    val newlyCompleted: Boolean,
)

sealed interface FinalizeError {
    data object SessionNotFound : FinalizeError

    /** The session still has cards to rate, or was abandoned / unavailable. */
    data object NotFinishable : FinalizeError

    data object StorageFailure : FinalizeError
}

/** Leaving the result screen (home or next session) completes the session and ends the undo right. */
class FinalizeSession(
    private val store: LearningStore,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(sessionId: SessionId): DomainResult<FinalizeOutcome, FinalizeError> =
        guardStorage(FinalizeError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(FinalizeError.SessionNotFound)
                when (session.status) {
                    SessionStatus.COMPLETED -> DomainResult.Ok(FinalizeOutcome(session, newlyCompleted = false))
                    SessionStatus.RESULT_PENDING -> {
                        val completed =
                            session.copy(
                                status = SessionStatus.COMPLETED,
                                undoableEventId = null,
                                completedAt = time.now(),
                            )
                        tx.saveSession(completed)
                        DomainResult.Ok(FinalizeOutcome(completed, newlyCompleted = true))
                    }
                    else -> DomainResult.Err(FinalizeError.NotFinishable)
                }
            }
        }
}

sealed interface SessionError {
    data object SessionNotFound : SessionError

    data object SessionNotActive : SessionError

    data object CardsUnavailable : SessionError

    data object StorageFailure : SessionError
}

/** Explicitly gives up an unfinished session. Ratings already made keep their review schedule. */
class AbandonSession(
    private val store: LearningStore,
) {
    suspend operator fun invoke(sessionId: SessionId): DomainResult<Unit, SessionError> =
        guardStorage(SessionError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(SessionError.SessionNotFound)
                if (session.status != SessionStatus.ACTIVE) return@transaction DomainResult.Err(SessionError.SessionNotActive)
                tx.saveSession(session.copy(status = SessionStatus.ABANDONED, undoableEventId = null))
                DomainResult.Ok(Unit)
            }
        }
}

/** Re-entering a session from home: the previous rating can no longer be undone (PRD 5.2). */
class ResumeSession(
    private val store: LearningStore,
) {
    suspend operator fun invoke(
        sessionId: SessionId,
        availableCardIds: Set<CardId>? = null,
    ): DomainResult<SessionView, SessionError> =
        guardStorage(SessionError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(SessionError.SessionNotFound)
                if (!session.status.isOpen) return@transaction DomainResult.Err(SessionError.SessionNotActive)
                val events = tx.events(sessionId)
                val reconciled =
                    if (availableCardIds ==
                        null
                    ) {
                        session
                    } else {
                        SessionRules.reconcileAvailability(session, events, availableCardIds)
                    }
                val resumed = reconciled.copy(undoableEventId = null)
                if (resumed != session) tx.saveSession(resumed)
                if (resumed.status == SessionStatus.UNAVAILABLE) return@transaction DomainResult.Err(SessionError.CardsUnavailable)
                DomainResult.Ok(SessionRules.view(resumed, events))
            }
        }
}

/**
 * Normalises state after an app restart: a result-pending session is completed and no open session
 * keeps an undo right.
 */
class RecoverSessions(
    private val store: LearningStore,
    private val time: CurrentTime,
) {
    suspend operator fun invoke(availablePackVersions: Set<String>? = null) {
        store.transaction { tx ->
            val original = tx.openSession() ?: return@transaction
            val open =
                if (availablePackVersions != null && original.packVersion !in availablePackVersions) {
                    SessionRules.reconcileAvailability(original, tx.events(original.id), emptySet())
                } else {
                    original
                }
            when (open.status) {
                SessionStatus.RESULT_PENDING ->
                    tx.saveSession(open.copy(status = SessionStatus.COMPLETED, undoableEventId = null, completedAt = time.now()))
                else -> if (open != original || open.undoableEventId != null) tx.saveSession(open.copy(undoableEventId = null))
            }
        }
    }
}

// ---- Read --------------------------------------------------------------------------------------

sealed interface LoadError {
    data object SessionNotFound : LoadError

    data object StorageFailure : LoadError
}

class LoadSession(
    private val store: LearningStore,
) {
    suspend operator fun invoke(
        sessionId: SessionId,
        availableCardIds: Set<CardId>? = null,
    ): DomainResult<SessionView, LoadError> =
        guardStorage(LoadError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.session(sessionId) ?: return@transaction DomainResult.Err(LoadError.SessionNotFound)
                DomainResult.Ok(reconciledView(tx, session, availableCardIds))
            }
        }

    /** The open session, if any, for the home screen's resume card. */
    suspend fun open(availableCardIds: Set<CardId>? = null): DomainResult<SessionView?, LoadError> =
        guardStorage(LoadError.StorageFailure) {
            store.transaction { tx ->
                val session = tx.openSession() ?: return@transaction DomainResult.Ok(null)
                val view = reconciledView(tx, session, availableCardIds)
                DomainResult.Ok(view.takeIf { it.session.status.isOpen })
            }
        }

    private suspend fun reconciledView(
        tx: LearningTransaction,
        session: Session,
        availableCardIds: Set<CardId>?,
    ): SessionView {
        val events = tx.events(session.id)
        val current = if (availableCardIds == null) session else SessionRules.reconcileAvailability(session, events, availableCardIds)
        if (current != session) tx.saveSession(current)
        return SessionRules.view(current, events)
    }
}
