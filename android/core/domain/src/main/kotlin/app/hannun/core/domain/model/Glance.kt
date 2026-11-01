package app.hannun.core.domain.model

import java.time.Instant

/**
 * One glance-training answer. [exposureMs] is the planned exposure; [shownMs] is what the screen
 * estimated from Compose frame timestamps during exposure. It is not a display measurement.
 * Correctness is derived, never supplied.
 */
data class GlanceTrial(
    val id: String,
    val sessionId: String,
    val cardId: CardId,
    val exposureMs: Int,
    val shownMs: Int,
    val choice: CardId,
    val answeredAt: Instant,
) {
    init {
        require(id.isNotBlank() && id.length <= 64 && sessionId.isNotBlank() && sessionId.length <= 64)
        require(exposureMs in GLANCE_MIN_MS..GLANCE_MAX_MS)
        require(shownMs in 0..GLANCE_MAX_SHOWN_MS)
    }

    val correct: Boolean get() = choice == cardId

    companion object {
        const val GLANCE_START_MS = 1000
        const val GLANCE_MIN_MS = 100
        const val GLANCE_MAX_MS = 2000
        const val GLANCE_MAX_SHOWN_MS = 10_000
    }
}

/** Per-session summary for the progress chart. */
data class GlanceSessionStat(
    val sessionId: String,
    val startedAt: Instant,
    val trials: Int,
    val correct: Int,
    /** Mean planned exposure of the session's trials; it falls as recognition gets faster. */
    val meanExposureMs: Int,
)
