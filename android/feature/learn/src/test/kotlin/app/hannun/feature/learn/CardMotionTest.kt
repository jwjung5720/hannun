package app.hannun.feature.learn

import app.hannun.core.domain.model.Rating
import io.kotest.matchers.doubles.plusOrMinus
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CardMotionTest {
    @Test
    fun `drag follows the exact HTML distance rotation and physical stamp formulas`() {
        val positive = CardMotion.follow(60f)
        positive.translationX shouldBe 48f
        positive.rotation shouldBe 2f
        CardMotion.stamp(Rating.GOT_IT, 65f) shouldBe 1f
        CardMotion.stamp(Rating.AGAIN, 65f) shouldBe 0f
        CardMotion.stamp(Rating.AGAIN, -130f) shouldBe 1f
        CardMotion.follow(-60f).translationX shouldBe -48f
        CardMotion.follow(-60f).rotation shouldBe -2f
    }

    @Test
    fun `two rear cards rise with a shared clamped progress value`() {
        CardMotion.stack(1, 0f).translationY shouldBe 12f
        CardMotion.stack(2, 0f).translationY shouldBe 24f
        CardMotion.stack(1, 120f).scale shouldBe 1f
        CardMotion.stack(2, -120f).scale.toDouble() shouldBe (0.94 plusOrMinus 0.0001)
        CardMotion.stack(2, 600f).translationY shouldBe 12f
        CardMotion.stack(1, 60f).translationY shouldBe 6f
    }

    @Test
    fun `flight preserves physical direction and documented duration while reduced motion is immediate`() {
        val left = CardMotion.flight(Rating.AGAIN, 300f)
        left.translationX shouldBe -390f
        left.rotation shouldBe -18f
        left.alpha shouldBe 0.4f
        CardMotion.flight(Rating.GOT_IT, 300f).translationX shouldBe 390f
        CardMotion.duration(CardAnimation.FLIGHT, MotionMode.FULL) shouldBe 240
        CardMotion.duration(CardAnimation.RISE, MotionMode.FULL) shouldBe 280
        CardMotion.duration(CardAnimation.NUDGE, MotionMode.FULL) shouldBe 420
        CardAnimation.entries.forEach { CardMotion.duration(it, MotionMode.REDUCED) shouldBe 0 }
    }
}
