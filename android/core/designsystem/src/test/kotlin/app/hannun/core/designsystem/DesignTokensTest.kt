package app.hannun.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class DesignTokensTest {
    private fun contrast(
        first: Color,
        second: Color,
    ): Double {
        val a = first.luminance().toDouble()
        val b = second.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    @Test
    fun `A11Y-05 both palettes provide 4 point 5 contrast for body buttons and muted copy`() {
        listOf(HannunPalettes.Peach, HannunPalettes.Ink).forEach { colors ->
            (contrast(colors.onSurface, colors.background) >= 4.5) shouldBe true
            (contrast(colors.muted, colors.background) >= 4.5) shouldBe true
            (contrast(colors.onPrimary, colors.primary) >= 4.5) shouldBe true
            (contrast(colors.onSecondary, colors.secondary) >= 4.5) shouldBe true
            (contrast(colors.largeAccent, colors.background) >= 3.0) shouldBe true
            (contrast(colors.onRatingAgain, colors.ratingAgain) >= 4.5) shouldBe true
            (contrast(colors.onRatingKnown, colors.ratingKnown) >= 4.5) shouldBe true
            (contrast(colors.audioInk, colors.audioSoft) >= 4.5) shouldBe true
            (contrast(colors.onStudyTag, colors.studyTag) >= 4.5) shouldBe true
            (contrast(colors.onZoomSurface, colors.zoomSurface) >= 4.5) shouldBe true
            (contrast(colors.zoomOutline, colors.zoomSurface) >= 3.0) shouldBe true
            (contrast(colors.onResultNote, colors.resultNote) >= 4.5) shouldBe true
            (contrast(colors.resultKnown, colors.surface) >= 3.0) shouldBe true
            (contrast(colors.resultAgain, colors.surface) >= 3.0) shouldBe true
        }
    }

    @Test
    fun `A11Y-04 interactive tokens are at least 48 dp and match HTML layout scale`() {
        (HannunSpacing.Touch.value >= 48f) shouldBe true
        HannunSpacing.Unit.value shouldBe 8f
        HannunSpacing.Screen.value shouldBe 24f
    }
}
