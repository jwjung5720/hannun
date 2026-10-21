package app.hannun.feature.learn

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.FocusRegion
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionId
import app.hannun.core.domain.model.SessionView
import app.hannun.core.domain.usecase.RatingOutcome
import app.hannun.core.domain.usecase.SkipOutcome
import app.hannun.core.domain.usecase.UndoOutcome

@Immutable
data class CardUi(
    val id: CardId,
    val category: Category,
    val korean: String,
    val meaning: String,
    val image: String,
    val audio: String,
    val context: String = "",
    val phraseKorean: String = "",
    val phraseText: String = "",
    val alt: String = "",
    val focus: FocusRegion = FocusRegion(0.0, 0.0, 1.0, 1.0),
    val reading: String? = null,
    val note: String? = null,
    val revision: Int = 1,
    val contentLanguage: app.hannun.core.domain.model.AppLanguage = app.hannun.core.domain.model.AppLanguage.EN,
    val fellBack: Boolean = false,
    val unreviewed: Boolean = false,
)

/** A defensive copy with no mutable collection exposed to Compose or callers. */
@Stable
class CardQueue(
    cards: List<CardUi> = emptyList(),
) : AbstractList<CardUi>() {
    private val entries = cards.toList()
    override val size: Int get() = entries.size

    override fun get(index: Int): CardUi = entries[index]
}

enum class MotionMode { FULL, REDUCED }

enum class CommitSource { SWIPE, BUTTON, KEY }

enum class LearnError { STORAGE, CONTENT, UNAVAILABLE }

enum class OperationKind { UNDO, SKIP }

sealed interface LearnRetry {
    data class Rate(
        val direction: Rating,
    ) : LearnRetry

    data object Undo : LearnRetry

    data object Skip : LearnRetry
}

data class PendingOperation(
    val kind: OperationKind,
    val token: Long,
)

data class AnswerStrip(
    val card: CardUi,
    val rating: Rating,
    val token: Long,
)

sealed interface LearnPhase {
    data object Idle : LearnPhase

    data class Committing(
        val token: Long,
        val direction: Rating,
        val flightDone: Boolean = false,
        val outcome: RatingOutcome? = null,
    ) : LearnPhase {
        val saved: Boolean get() = outcome != null
    }

    data class Returning(
        val token: Long,
    ) : LearnPhase
}

@Stable
data class LearnState(
    val sessionId: SessionId,
    val view: SessionView? = null,
    val loading: Boolean = true,
    val front: CardUi? = null,
    val stack: CardQueue = CardQueue(),
    val phase: LearnPhase = LearnPhase.Idle,
    val strip: AnswerStrip? = null,
    val imageError: Boolean = false,
    val error: LearnError? = null,
    val undoAvailable: Boolean = false,
    val motion: MotionMode = MotionMode.FULL,
    val operation: PendingOperation? = null,
    val token: Long = 0,
    val exitRequested: Boolean = false,
    val retry: LearnRetry? = null,
    val localizing: Boolean = false,
    val localeReady: Boolean = true,
)

sealed interface LearnIntent {
    data object RetryFailed : LearnIntent

    data object CardTapped : LearnIntent

    data class Commit(
        val direction: Rating,
        val source: CommitSource,
    ) : LearnIntent

    data class SaveSucceeded(
        val token: Long,
        val outcome: RatingOutcome,
    ) : LearnIntent

    data class SaveFailed(
        val token: Long,
    ) : LearnIntent

    data class FlightFinished(
        val token: Long,
    ) : LearnIntent

    data class ReturnFinished(
        val token: Long,
    ) : LearnIntent

    data class StripExpired(
        val token: Long,
    ) : LearnIntent

    data object UndoClicked : LearnIntent

    data class UndoSucceeded(
        val token: Long,
        val outcome: UndoOutcome,
    ) : LearnIntent

    data object SkipCard : LearnIntent

    data class SkipSucceeded(
        val token: Long,
        val outcome: SkipOutcome,
    ) : LearnIntent

    data class OperationFailed(
        val token: Long,
    ) : LearnIntent

    data class ImageFailed(
        val cardId: CardId,
    ) : LearnIntent

    data class ImageLoaded(
        val cardId: CardId,
    ) : LearnIntent

    data object RetryImage : LearnIntent

    data object Backgrounded : LearnIntent

    data object ListenClicked : LearnIntent

    data object StripListenClicked : LearnIntent

    data object StripPhraseClicked : LearnIntent

    data object ZoomClicked : LearnIntent

    data object ReportClicked : LearnIntent

    data object LeaveClicked : LearnIntent

    data object LeaveConfirmed : LearnIntent

    data class MotionChanged(
        val mode: MotionMode,
    ) : LearnIntent
}

sealed interface LearnEffect {
    data object Nudge : LearnEffect

    data object ShowHint : LearnEffect

    data object StopAudio : LearnEffect

    data object CommitHaptic : LearnEffect

    data object CancelStripTimer : LearnEffect

    data object NoCards : LearnEffect

    data class Rate(
        val token: Long,
        val cardId: CardId,
        val rating: Rating,
    ) : LearnEffect

    data class Fly(
        val token: Long,
        val rating: Rating,
        val motion: MotionMode,
    ) : LearnEffect

    data class Return(
        val token: Long,
        val motion: MotionMode,
    ) : LearnEffect

    data class StartStripTimer(
        val token: Long,
    ) : LearnEffect

    data class Undo(
        val token: Long,
    ) : LearnEffect

    data class Skip(
        val token: Long,
        val cardId: CardId,
    ) : LearnEffect

    data class ReloadImage(
        val cardId: CardId,
    ) : LearnEffect

    data class LastAnswer(
        val card: CardUi,
    ) : LearnEffect

    data class NavigateToResult(
        val sessionId: SessionId,
    ) : LearnEffect

    data object NavigateHome : LearnEffect

    data class PlayAudio(
        val cardId: CardId,
    ) : LearnEffect

    data class OpenZoom(
        val cardId: CardId,
    ) : LearnEffect

    data class OpenReport(
        val cardId: CardId,
    ) : LearnEffect

    data class OpenPhrase(
        val cardId: CardId,
    ) : LearnEffect

    data object ConfirmLeave : LearnEffect
}

data class LearnTransition(
    val state: LearnState,
    val effects: List<LearnEffect> = emptyList(),
)
