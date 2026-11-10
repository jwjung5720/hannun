package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.GalleryPhoto
import app.hannun.core.domain.model.SignTextLine
import app.hannun.core.domain.model.SignTextReading
import app.hannun.core.domain.model.TextBox
import app.hannun.feature.gallery.GalleryIntent
import app.hannun.feature.gallery.GalleryScreen
import app.hannun.feature.gallery.GalleryState
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GallerySignTextScreenTest {
    @get:Rule val compose = createComposeRule()

    private val reading =
        SignTextReading(
            listOf(
                SignTextLine("버스정류장", TextBox(0.1f, 0.2f, 0.9f, 0.5f), selected = true),
                SignTextLine("BUS STOP", TextBox(0.2f, 0.6f, 0.8f, 0.7f), selected = false),
            ),
            1600,
            1200,
        )
    private val photo = GalleryPhoto("a.jpg", Instant.parse("2026-11-01T09:00:00Z"), "버스정류장\nBUS STOP", reading)

    private fun show(
        item: GalleryPhoto = photo,
        retake: () -> Unit = {},
        action: (GalleryIntent) -> Unit = {},
    ) {
        compose.setContent {
            HannunTheme {
                GalleryScreen(
                    GalleryState(loading = false, photos = listOf(item), latestPhoto = item.photo, canRead = true, canTranslate = true),
                    action,
                    {},
                    retake,
                    {},
                    { _, _, _, modifier -> Box(modifier) },
                )
            }
        }
    }

    @Test fun `only the chosen sign lettering is shown and translated until other lines are revealed`() {
        show()
        compose.onNodeWithTag("sign-text").performScrollTo().assertIsDisplayed()
        compose.onAllNodesWithText("BUS STOP").fetchSemanticsNodes().size shouldBe 0
        compose.onNodeWithTag("translation-input").performScrollTo().assert(hasText("버스정류장", substring = false))

        compose.onNodeWithText("Show all recognized lines").performScrollTo().performClick()
        compose.onNodeWithText("BUS STOP").performScrollTo().assertIsDisplayed()
    }

    @Test fun `boxes on the photo toggle a line and report their state`() {
        var action: GalleryIntent? = null
        show(action = { action = it })
        compose.onNodeWithContentDescription("Line: 버스정류장").assertIsOn()
        compose.onNodeWithContentDescription("Line: BUS STOP").assertIsOff().performClick()
        action shouldBe GalleryIntent.SelectLine("a.jpg", 1, true)
        compose.onNodeWithContentDescription("Line: 버스정류장").performClick()
        action shouldBe GalleryIntent.SelectLine("a.jpg", 0, false)
    }

    @Test fun `an unsure line is marked and the learner is asked to retake instead of fixing Korean`() {
        var retakes = 0
        val unsure =
            photo.copy(
                reading =
                    reading.copy(
                        lines =
                            reading.lines + SignTextLine("4골정 &그기", TextBox(0.2f, 0.75f, 0.7f, 0.85f), selected = false, confidence = 0.1f),
                    ),
            )
        show(unsure, retake = { retakes++ })
        compose.onNodeWithContentDescription("Line: 4골정 &그기, may be misread").assertIsOff()
        compose
            .onNodeWithText(
                "Dashed boxes may be misread. A closer, straight-on photo often reads better.",
            ).performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Take a closer photo").performScrollTo().performClick()
        retakes shouldBe 1
        compose.onAllNodesWithText("Correct any reading errors", substring = true).fetchSemanticsNodes().size shouldBe 0
    }

    @Test fun `a translation of unsure text warns that the meaning may be wrong`() {
        val chosen =
            photo.copy(
                reading =
                    reading.copy(
                        lines = listOf(SignTextLine("4골정", TextBox(0.2f, 0.2f, 0.7f, 0.5f), selected = true, confidence = 0.1f)),
                    ),
            )
        show(chosen.copy(recognizedText = "4골정"))
        compose.onNodeWithText("Part of this text may be misread, so the meaning may be wrong.").performScrollTo().assertIsDisplayed()
    }

    @Test fun `nothing chosen explains how to add a line`() {
        show(photo.copy(reading = reading.copy(lines = reading.lines.map { it.copy(selected = false) })))
        compose.onNodeWithText("No sign text is chosen. Tap a box on the photo or a line below.").performScrollTo().assertIsDisplayed()
    }

    @Test fun `photos read before line boxes existed keep showing their text`() {
        show(GalleryPhoto("a.jpg", Instant.parse("2026-11-01T09:00:00Z"), "출구"))
        compose.onNodeWithTag("sign-text").performScrollTo().assert(hasText("출구"))
        compose.onAllNodesWithText("Show all recognized lines").fetchSemanticsNodes().size shouldBe 0
    }
}
