package app.hannun.feature.glance

import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceSessionStat

enum class GlanceError { STORAGE, CONTENT }

/** LOADING: waiting for the sign image to be drawn. SHOWING: the timed exposure. CHOOSING: masked. */
enum class GlancePhase { INTRO, LOADING, SHOWING, CHOOSING, FEEDBACK, SUMMARY }

/** What is flashed: the sign image (and its Korean only as a fallback when the image fails). */
data class GlanceStimulus(
    val cardId: CardId,
    val image: String,
    val korean: String,
)

data class GlanceChoice(
    val id: CardId,
    val meaning: String,
    val language: AppLanguage,
)

/** Exists only after an answer was saved. */
data class GlanceVerdict(
    val picked: CardId,
    val correct: Boolean,
    val korean: String,
    val meaning: String,
    val language: AppLanguage,
    val shownMs: Int,
    /** The card's exposure for its next appearance after this answer. */
    val nextExposureMs: Int,
)

data class GlanceRound(
    val index: Int,
    val total: Int,
    val stimulus: GlanceStimulus,
    val exposureMs: Int,
)

data class GlanceSummary(
    val correct: Int,
    val total: Int,
    /** Mean exposure of this session's cards before and after it. */
    val beforeMs: Int,
    val afterMs: Int,
)

data class GlanceState(
    val loading: Boolean = true,
    val busy: Boolean = false,
    val available: Boolean = false,
    val phase: GlancePhase = GlancePhase.INTRO,
    val round: GlanceRound? = null,
    /** Empty until the image is masked, so meanings are never on screen with the sign. */
    val choices: List<GlanceChoice> = emptyList(),
    val verdict: GlanceVerdict? = null,
    val summary: GlanceSummary? = null,
    val sessions: List<GlanceSessionStat> = emptyList(),
    val error: GlanceError? = null,
    val canRetry: Boolean = false,
)

sealed interface GlanceIntent {
    data object Start : GlanceIntent

    /** The sign image was drawn; timing starts now. */
    data object Shown : GlanceIntent

    /** The screen masked the image after measuring [shownMs] on frame timestamps. */
    data class Hidden(
        val shownMs: Int,
    ) : GlanceIntent

    data class Choose(
        val id: CardId,
    ) : GlanceIntent

    data object Next : GlanceIntent

    /** The app left the foreground during loading or exposure; the round is shown again, unrecorded. */
    data object Interrupted : GlanceIntent

    data object Retry : GlanceIntent

    data object Restart : GlanceIntent
}
