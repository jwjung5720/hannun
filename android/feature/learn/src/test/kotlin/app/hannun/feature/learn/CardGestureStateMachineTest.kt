package app.hannun.feature.learn

import app.hannun.core.domain.model.Rating
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class CardGestureStateMachineTest {
    @Test
    fun `GES-01 seven dp up is a tap including eight dp boundary`() {
        listOf(7f, 8f).forEach { distance ->
            val gesture = CardGestureStateMachine(360f)
            gesture.down(1)
            gesture.up(1, distance, 0f) shouldBe GestureOutput.Tap
            gesture.phase shouldBe GesturePhase.IDLE
        }
    }

    @Test
    fun `GES-02 nine dp ambiguous movement is neither tap nor rating`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.move(1, 9f, 9f)
        gesture.up(1, 9f, 9f) shouldBe GestureOutput.Cancelled
    }

    @Test
    fun `GES-03 and 04 horizontal lock requires twelve dp and strict 1 point 3 ratio`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.move(1, 11.99f, 0f) shouldBe GestureOutput.None
        gesture.move(1, 13f, 13f / 1.2f) shouldBe GestureOutput.None
        gesture.move(1, 13f, 10f) shouldBe GestureOutput.None
        gesture.move(1, 13f, 13f / 1.4f) shouldBe GestureOutput.Drag(13f)
        gesture.phase shouldBe GesturePhase.DRAGGING
    }

    @Test
    fun `GES-05 through 09 distance clamp maps physical left and right regardless of layout`() {
        listOf(360f to 72f, 200f to 56f, 600f to 96f).forEach { (width, threshold) ->
            listOf(-1f to Rating.AGAIN, 1f to Rating.GOT_IT).forEach { (sign, rating) ->
                val gesture = CardGestureStateMachine(width)
                gesture.down(1)
                gesture.move(1, sign * 13f, 0f)
                gesture.up(1, sign * (threshold - 0.01f), 0f) shouldBe GestureOutput.SnapBack
                gesture.down(1)
                gesture.move(1, sign * 13f, 0f)
                gesture.up(1, sign * threshold, 0f) shouldBe GestureOutput.Commit(rating)
                gesture.phase shouldBe GesturePhase.COMMITTED
            }
        }
    }

    @Test
    fun `GES-10 vertical intent cancels while a locked drag ignores vertical motion`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.move(1, 2f, 12f) shouldBe GestureOutput.Cancelled
        gesture.up(1, 90f, 12f) shouldBe GestureOutput.Cancelled
        gesture.down(1)
        gesture.move(1, 13f, 0f)
        gesture.move(1, 80f, 200f) shouldBe GestureOutput.Drag(80f)
        gesture.up(1, 80f, 200f) shouldBe GestureOutput.Commit(Rating.GOT_IT)
    }

    @Test
    fun `GES-11 drag cancellation snaps back without evaluating`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.move(1, -80f, 0f)
        gesture.cancel(1) shouldBe GestureOutput.SnapBack
        gesture.phase shouldBe GesturePhase.IDLE
    }

    @Test
    fun `GES-13 secondary pointer cannot move end cancel or replace the primary pointer`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1, 10f, 10f)
        gesture.down(2, 100f, 0f) shouldBe GestureOutput.None
        gesture.move(2, 200f, 0f) shouldBe GestureOutput.None
        gesture.up(2, 200f, 0f) shouldBe GestureOutput.None
        gesture.cancel(2) shouldBe GestureOutput.None
        gesture.move(1, -70f, 10f) shouldBe GestureOutput.Drag(-80f)
        gesture.up(1, -70f, 10f) shouldBe GestureOutput.Commit(Rating.AGAIN)
    }

    @Test
    fun `GES-14 committed gestures reject new pointers until explicitly reset`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.up(1, 80f, 0f) shouldBe GestureOutput.Commit(Rating.GOT_IT)
        gesture.down(2) shouldBe GestureOutput.None
        gesture.up(2, 0f, 0f) shouldBe GestureOutput.None
        gesture.reset()
        gesture.down(2)
        gesture.up(2, 0f, 0f) shouldBe GestureOutput.Tap
    }

    @Test
    fun `GES-15 consumed child inputs and disabled input never start tracking`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1, childConsumed = true)
        gesture.up(1, 100f, 0f) shouldBe GestureOutput.None
        gesture.down(2, enabled = false)
        gesture.move(2, 100f, 0f) shouldBe GestureOutput.None
        gesture.phase shouldBe GesturePhase.IDLE
    }

    @Test
    fun `moving away then returning to the origin is not a tap`() {
        val gesture = CardGestureStateMachine(360f)
        gesture.down(1)
        gesture.move(1, 9f, 0f)
        gesture.up(1, 0f, 0f) shouldBe GestureOutput.Cancelled
    }
}
