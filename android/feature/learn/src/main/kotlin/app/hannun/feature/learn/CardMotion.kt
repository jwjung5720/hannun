package app.hannun.feature.learn

import app.hannun.core.domain.model.Rating
import kotlin.math.abs

data class CardTransform(
    val translationX: Float,
    val rotation: Float,
    val alpha: Float = 1f,
)

data class StackTransform(
    val translationY: Float,
    val scale: Float,
)

enum class CardAnimation { FLIGHT, RISE, NUDGE }

/** HTML geometry in dp/degrees. Hosts read animated values only in their graphicsLayer lambdas. */
object CardMotion {
    fun follow(dx: Float) = CardTransform(dx * 0.8f, dx / 30f)

    fun stamp(
        rating: Rating,
        dx: Float,
    ): Float {
        val matches = if (rating == Rating.AGAIN) dx < 0f else dx > 0f
        return if (matches) (abs(dx) / 65f).coerceAtMost(1f) else 0f
    }

    fun stack(
        depth: Int,
        dx: Float,
    ): StackTransform {
        require(depth in 1..2)
        val progress = (abs(dx) / 120f).coerceAtMost(1f)
        return if (depth == 1) {
            StackTransform(12f * (1f - progress), 0.94f + 0.06f * progress)
        } else {
            StackTransform(24f - 12f * progress, 0.88f + 0.06f * progress)
        }
    }

    fun flight(
        rating: Rating,
        width: Float,
    ): CardTransform {
        val sign = if (rating == Rating.AGAIN) -1f else 1f
        return CardTransform(sign * width * 1.3f, sign * 18f, 0.4f)
    }

    fun duration(
        animation: CardAnimation,
        motion: MotionMode,
    ): Int =
        if (motion == MotionMode.REDUCED) {
            0
        } else {
            when (animation) {
                CardAnimation.FLIGHT -> 240
                CardAnimation.RISE -> 280
                CardAnimation.NUDGE -> 420
            }
        }
}
