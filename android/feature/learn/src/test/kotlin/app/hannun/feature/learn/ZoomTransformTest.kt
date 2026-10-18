package app.hannun.feature.learn

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

class ZoomTransformTest {
    @Test
    fun `zoom is clamped to one through four and panning cannot expose space beyond the image`() {
        val zoomed = ZoomTransform().update(5f, 10_000f, -10_000f, 360f, 420f)
        zoomed shouldBe ZoomTransform(4f, 540f, -630f)
        zoomed.update(.5f, 0f, 0f, 360f, 420f) shouldBe ZoomTransform()
    }

    @Test
    fun `double tap alternates one and two and shrinking the viewport clamps existing offsets`() {
        val zoomed = ZoomTransform().doubleTap(360f, 420f).update(2f, 180f, 210f, 360f, 420f)
        zoomed.update(2f, 0f, 0f, 100f, 80f) shouldBe ZoomTransform(2f, 50f, 40f)
        zoomed.doubleTap(360f, 420f) shouldBe ZoomTransform()
    }

    @Test
    fun `repeated gestures and invalid deltas never leave finite clamped coordinates`() {
        val random = Random(11)
        var value = ZoomTransform()
        repeat(500) {
            value =
                value.update(random.nextFloat() * 8f, random.nextFloat() * 2000f - 1000f, random.nextFloat() * 2000f - 1000f, 360f, 420f)
            check(value.scale in 1f..4f)
            check(abs(value.x) <= 360f * (value.scale - 1f) / 2)
            check(abs(value.y) <= 420f * (value.scale - 1f) / 2)
        }
        value.update(Float.NaN, Float.POSITIVE_INFINITY, Float.NaN, 360f, 420f) shouldBe value
    }
}
