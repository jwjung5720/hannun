package app.hannun.feature.learn

import app.hannun.core.domain.model.Rating
import kotlin.math.abs
import kotlin.math.max

enum class GesturePhase { IDLE, PRESSED, DRAGGING, CANCELLED, COMMITTED }

sealed interface GestureOutput {
    data object None : GestureOutput

    data object Tap : GestureOutput

    data object Cancelled : GestureOutput

    data object SnapBack : GestureOutput

    data class Drag(
        val dx: Float,
    ) : GestureOutput

    data class Commit(
        val rating: Rating,
    ) : GestureOutput
}

/** Coordinates and width are dp. Direction is physical and never depends on layout direction. */
class CardGestureStateMachine(
    width: Float,
) {
    init {
        require(width.isFinite() && width > 0f)
    }

    private val threshold = (width * 0.2f).coerceIn(56f, 96f)
    var phase = GesturePhase.IDLE
        private set
    private var pointer: Long? = null
    private var originX = 0f
    private var originY = 0f
    private var dx = 0f
    private var peakDistanceSquared = 0f

    fun down(
        pointerId: Long,
        x: Float = 0f,
        y: Float = 0f,
        childConsumed: Boolean = false,
        enabled: Boolean = true,
    ): GestureOutput {
        if (phase != GesturePhase.IDLE || pointer != null || childConsumed || !enabled) return GestureOutput.None
        pointer = pointerId
        originX = x
        originY = y
        dx = 0f
        peakDistanceSquared = 0f
        phase = GesturePhase.PRESSED
        return GestureOutput.None
    }

    fun move(
        pointerId: Long,
        x: Float,
        y: Float,
    ): GestureOutput {
        if (pointerId != pointer || phase == GesturePhase.CANCELLED) return GestureOutput.None
        dx = x - originX
        val dy = y - originY
        peakDistanceSquared = max(peakDistanceSquared, dx * dx + dy * dy)
        if (phase == GesturePhase.PRESSED) {
            if (abs(dx) >= 12f && abs(dx) > 1.3f * abs(dy)) {
                phase = GesturePhase.DRAGGING
            } else if (abs(dy) >= 12f) {
                phase = GesturePhase.CANCELLED
                return GestureOutput.Cancelled
            }
        }
        return if (phase == GesturePhase.DRAGGING) GestureOutput.Drag(dx) else GestureOutput.None
    }

    fun up(
        pointerId: Long,
        x: Float,
        y: Float,
    ): GestureOutput {
        if (pointerId != pointer) return GestureOutput.None
        move(pointerId, x, y)
        val output =
            when (phase) {
                GesturePhase.DRAGGING ->
                    if (abs(dx) >= threshold) {
                        GestureOutput.Commit(if (dx < 0f) Rating.AGAIN else Rating.GOT_IT)
                    } else {
                        GestureOutput.SnapBack
                    }
                GesturePhase.PRESSED -> if (peakDistanceSquared <= 64f) GestureOutput.Tap else GestureOutput.Cancelled
                else -> GestureOutput.Cancelled
            }
        reset()
        if (output is GestureOutput.Commit) phase = GesturePhase.COMMITTED
        return output
    }

    fun cancel(pointerId: Long): GestureOutput {
        if (pointerId != pointer) return GestureOutput.None
        val output = if (phase == GesturePhase.DRAGGING) GestureOutput.SnapBack else GestureOutput.Cancelled
        reset()
        return output
    }

    /** The host resets only after its flight/return completes or the card identity changes. */
    fun reset() {
        pointer = null
        phase = GesturePhase.IDLE
        dx = 0f
        peakDistanceSquared = 0f
    }
}
