package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.GlanceSessionStat
import app.hannun.feature.glance.GLANCE_FIXATION_MS
import app.hannun.feature.glance.GlanceChoice
import app.hannun.feature.glance.GlanceImage
import app.hannun.feature.glance.GlanceIntent
import app.hannun.feature.glance.GlancePhase
import app.hannun.feature.glance.GlanceRound
import app.hannun.feature.glance.GlanceScreen
import app.hannun.feature.glance.GlanceState
import app.hannun.feature.glance.GlanceStimulus
import app.hannun.feature.glance.GlanceSummary
import app.hannun.feature.glance.GlanceVerdict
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
class GlanceScreenTest {
    @get:Rule val compose = createComposeRule()

    private val round = GlanceRound(0, 10, GlanceStimulus(CardId("exit"), "exit.webp", "출구"), 400)
    private val base = GlanceState(loading = false, available = true)

    /** Reports the image as drawn immediately, like a cached asset. */
    private val instantImage: GlanceImage = { _, _, onLoaded, _, modifier ->
        LaunchedEffect(Unit) { onLoaded() }
        Box(modifier)
    }

    @Test
    fun `intro explains the exercise and summarizes glance time`() {
        var last: GlanceIntent? = null
        val sessions =
            listOf(
                GlanceSessionStat("a", Instant.parse("2026-10-30T00:00:00Z"), 10, 7, 1000),
                GlanceSessionStat("b", Instant.parse("2026-10-31T00:00:00Z"), 10, 8, 640),
            )
        compose.setContent { HannunTheme { GlanceScreen(base.copy(sessions = sessions), { last = it }, {}, instantImage) } }
        compose.onNodeWithText("First session 1000 ms, latest 640 ms").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start").performClick()
        last shouldBe GlanceIntent.Start
    }

    @Test
    fun `a round waits for the drawn image and a fixation before timing starts`() {
        val intents = mutableListOf<GlanceIntent>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HannunTheme { GlanceScreen(base.copy(phase = GlancePhase.LOADING, round = round), { intents += it }, {}, instantImage) }
        }
        compose.mainClock.advanceTimeBy(GLANCE_FIXATION_MS - 100)
        intents shouldBe emptyList()
        compose.mainClock.advanceTimeBy(200)
        intents shouldBe listOf(GlanceIntent.Shown)
    }

    @Test
    fun `the exposure is masked after the planned time and reports the frame-measured duration`() {
        val intents = mutableListOf<GlanceIntent>()
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HannunTheme { GlanceScreen(base.copy(phase = GlancePhase.SHOWING, round = round), { intents += it }, {}, instantImage) }
        }
        compose.mainClock.advanceTimeBy(300)
        intents shouldBe emptyList()
        compose.mainClock.advanceTimeBy(200)
        val hidden = intents.single() as GlanceIntent.Hidden
        (hidden.shownMs in 400..450) shouldBe true
    }

    @Test
    fun `choosing covers the sign with a mask and offers meanings`() {
        var last: GlanceIntent? = null
        val choices =
            listOf(GlanceChoice(CardId("exit"), "Way out", AppLanguage.EN), GlanceChoice(CardId("takeout"), "To go", AppLanguage.EN))
        compose.setContent {
            HannunTheme {
                GlanceScreen(
                    base.copy(phase = GlancePhase.CHOOSING, round = round, choices = choices),
                    { last = it },
                    {},
                    instantImage,
                )
            }
        }
        compose.onNodeWithTag("glance-mask", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("출구").assertDoesNotExist()
        compose.onNodeWithText("To go").performScrollTo().performClick()
        last shouldBe GlanceIntent.Choose(CardId("takeout"))
    }

    @Test
    fun `feedback announces the verdict with timing and the Korean read as Korean`() {
        var last: GlanceIntent? = null
        val verdict = GlanceVerdict(CardId("exit"), true, "출구", "Way out", AppLanguage.EN, 412, 320)
        compose.setContent {
            HannunTheme {
                GlanceScreen(
                    base.copy(phase = GlancePhase.FEEDBACK, round = round, verdict = verdict),
                    { last = it },
                    {},
                    instantImage,
                )
            }
        }
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertExists()
        compose.onNodeWithText("Seen for 412 ms", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("Next time: 320 ms", useUnmergedTree = true).assertExists()
        val korean = compose.onNodeWithText("출구", useUnmergedTree = true).fetchSemanticsNode().config[SemanticsProperties.Text]
        korean.any { line ->
            line.spanStyles.any {
                it.item.localeList
                    ?.get(0)
                    ?.language == "ko"
            }
        } shouldBe true
        compose.onNodeWithText("Next").performScrollTo().performClick()
        last shouldBe GlanceIntent.Next
    }

    @Test
    fun `summary shows score and the change in glance time`() {
        compose.setContent {
            HannunTheme {
                GlanceScreen(base.copy(phase = GlancePhase.SUMMARY, summary = GlanceSummary(8, 10, 1000, 820)), {}, {}, instantImage)
            }
        }
        compose.onNodeWithText("8 of 10 correct").assertIsDisplayed()
        compose.onNodeWithText("Average glance time: 1000 ms → 820 ms").assertIsDisplayed()
        compose.onNodeWithText("Card reviews are not affected.").assertIsDisplayed()
    }
}
