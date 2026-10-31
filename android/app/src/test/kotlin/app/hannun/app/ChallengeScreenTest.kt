package app.hannun.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ChallengeKind
import app.hannun.feature.challenge.ChallengeActivityUi
import app.hannun.feature.challenge.ChallengeHighlight
import app.hannun.feature.challenge.ChallengeIntent
import app.hannun.feature.challenge.ChallengeLessonOption
import app.hannun.feature.challenge.ChallengeOptionUi
import app.hannun.feature.challenge.ChallengeOutcome
import app.hannun.feature.challenge.ChallengeScreen
import app.hannun.feature.challenge.ChallengeSign
import app.hannun.feature.challenge.ChallengeState
import app.hannun.feature.challenge.ChallengeSummary
import app.hannun.feature.challenge.ChallengeUiError
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ChallengeScreenTest {
    @get:Rule val compose = createComposeRule()

    private val compare =
        ChallengeActivityUi(
            "s1",
            "permission",
            "permission_compare",
            ChallengeKind.COMPARE,
            1,
            3,
            "Which sign says parking is allowed?",
            emptyList(),
            listOf(
                ChallengeOptionUi("yes", "주차 가능", true, emptyList()),
                ChallengeOptionUi("no", "주차 불가", true, emptyList()),
            ),
            null,
            null,
            AppLanguage.EN,
            false,
            true,
        )

    private fun show(
        state: ChallengeState,
        fontScale: Float = 1f,
        onExit: () -> Unit = {},
        onIntent: (ChallengeIntent) -> Unit = {},
    ) {
        compose.setContent {
            HannunTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    ChallengeScreen(state, onIntent, onExit)
                }
            }
        }
    }

    private fun textStyleOf(text: String): TextLayoutResult {
        val results = mutableListOf<TextLayoutResult>()
        compose.onAllNodesWithText(text, useUnmergedTree = true)[0].performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(results)
        }
        return results.single()
    }

    /** TalkBack switches voice only from locale spans in the semantics text, not from the paragraph style. */
    private fun announcedAsKorean(text: String): Boolean =
        compose
            .onAllNodesWithText(text, useUnmergedTree = true)[0]
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .any { line ->
                line.text == text &&
                    line.spanStyles.any {
                        it.start == 0 &&
                            it.end == text.length &&
                            it.item.localeList
                                ?.get(0)
                                ?.language == "ko"
                    }
            }

    @Test
    fun `TalkBack announces signs and Korean choices with a Korean locale`() {
        val explain =
            compare.copy(
                kind = ChallengeKind.ACTION,
                signs = listOf(ChallengeSign("촬영 금지", emptyList())),
                choices = listOf(ChallengeOptionUi("y", "주차 가능", true, emptyList()), ChallengeOptionUi("n", "Leave", false, emptyList())),
            )
        show(ChallengeState(loading = false, activity = explain))
        announcedAsKorean("촬영 금지") shouldBe true
        announcedAsKorean("주차 가능") shouldBe true
        announcedAsKorean("Leave") shouldBe false
    }

    @Test
    fun `TalkBack announces lesson terms with a Korean locale`() {
        show(ChallengeState(loading = false, lessons = listOf(ChallengeLessonOption("permission", listOf("가능"), 3, 2, false))))
        announcedAsKorean("가능") shouldBe true
    }

    @Test
    fun `at 200 percent the header title wraps only between words`() {
        show(ChallengeState(loading = false, activity = compare), fontScale = 2f)
        compose.onNodeWithText("Step 2 of 3").performScrollTo().assertIsDisplayed()
        val title = textStyleOf("Sign challenges")
        val text = title.layoutInput.text.text
        (0 until title.lineCount - 1).forEach { line ->
            text[title.getLineEnd(line) - 1].isWhitespace() shouldBe true
        }
    }

    @Test
    fun `lesson list shows the localized title and Korean terms and starts by lesson id`() {
        var last: ChallengeIntent? = null
        show(ChallengeState(loading = false, lessons = listOf(ChallengeLessonOption("permission", listOf("가능", "불가"), 3, 2, true)))) {
            last = it
        }
        compose.onNodeWithText("Allowed or not").assertIsDisplayed()
        compose.onNodeWithText("2 questions").assertIsDisplayed()
        textStyleOf("가능")
            .layoutInput.style.localeList!![0]
            .language shouldBe "ko"
        compose.onNodeWithText("Start").performScrollTo().performClick()
        last shouldBe ChallengeIntent.Start("permission")
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h640dp-mdpi")
    fun `Japanese chrome keeps Korean choices Korean and question text Japanese`() {
        val japanese = compare.copy(question = "駐車できるのはどちら？", language = AppLanguage.JA)
        compose.setContent {
            HannunTheme(
                japanese = true,
            ) { ChallengeScreen(ChallengeState(loading = false, activity = japanese), {}, {}) }
        }
        compose.onNodeWithText("看板チャレンジ").assertIsDisplayed()
        compose.onNodeWithText("全3中2番目").assertIsDisplayed()
        textStyleOf("駐車できるのはどちら？")
            .layoutInput.style.localeList!![0]
            .language shouldBe "ja"
        textStyleOf("주차 불가")
            .layoutInput.style.localeList!![0]
            .language shouldBe "ko"
    }

    @Test
    fun `home hides the challenge entry unless the route offers one`() {
        var opened = false
        val home =
            app.hannun.feature.home.HomeState(
                summary =
                    app.hannun.core.domain.usecase
                        .HomeSummary(3, 0, 3, 0, 10, null),
            )
        val offer =
            androidx.compose.runtime.mutableStateOf(false)
        compose.setContent {
            HannunTheme {
                app.hannun.feature.home
                    .HomeScreen(home, {}, {}, onChallenge = if (offer.value) ({ opened = true }) else null)
            }
        }
        compose.onNodeWithText("Sign challenges").assertDoesNotExist()
        offer.value = true
        compose.onNodeWithText("Sign challenges").performScrollTo().performClick()
        opened shouldBe true
    }

    @Test
    fun `a failed lesson list save disables starting until retry succeeds`() {
        show(
            ChallengeState(
                loading = false,
                lessons = listOf(ChallengeLessonOption("permission", listOf("가능"), 3, 2, false)),
                resume =
                    app.hannun.feature.challenge
                        .ChallengeResumeOption("s1", "permission", 1, 3),
                error = ChallengeUiError.STORAGE,
                canRetry = true,
            ),
        )
        compose.onNodeWithText("Start").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Continue").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Try again").assertIsEnabled()
    }

    @Test
    fun `each start button names its lesson for TalkBack and new lessons have titles`() {
        show(
            ChallengeState(
                loading = false,
                lessons =
                    listOf(
                        ChallengeLessonOption("transit", listOf("출구"), 3, 2, true),
                        ChallengeLessonOption("restroom", listOf("화장실"), 3, 2, true),
                    ),
            ),
        )
        compose.onNodeWithText("Station signs").assertIsDisplayed()
        compose.onNodeWithText("Restroom notices").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Start: Station signs").assertExists()
        compose.onNodeWithContentDescription("Start: Restroom notices").assertExists()
    }

    @Test
    fun `an empty release catalog explains that nothing is available yet`() {
        show(ChallengeState(loading = false))
        compose.onNodeWithText("No challenges are available yet.").assertIsDisplayed()
    }

    @Test
    fun `unanswered question exposes no verdict and announces Korean choices as Korean`() {
        var last: ChallengeIntent? = null
        show(ChallengeState(loading = false, activity = compare)) { last = it }
        compose.onNodeWithText("Step 2 of 3").assertIsDisplayed()
        compose.onNodeWithText("Correct").assertDoesNotExist()
        compose.onNodeWithText("Not this one").assertDoesNotExist()
        compose.onNodeWithText("Right answer").assertDoesNotExist()
        compose.onNodeWithText("Next").assertDoesNotExist()
        val korean = textStyleOf("주차 가능")
        korean.layoutInput.style.localeList!![0]
            .language shouldBe "ko"
        korean.layoutInput.style.fontFamily shouldBe app.hannun.core.designsystem.HannunKorean
        compose.onNodeWithText("주차 불가").performScrollTo().performClick()
        last shouldBe ChallengeIntent.Choose("no")
    }

    @Test
    fun `saved wrong answer shows the verdict politely, locks choices and offers next`() {
        var last: ChallengeIntent? = null
        val answered =
            compare.copy(
                choices =
                    compare.choices.map {
                        it.copy(highlights = listOf(ChallengeHighlight(3, 5)))
                    },
                outcome = ChallengeOutcome("no", "yes", false, "Parking is unavailable.", "가능 means parking is allowed."),
            )
        show(ChallengeState(loading = false, activity = answered)) { last = it }
        compose
            .onNodeWithText("Not this one", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
        compose
            .onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite), useUnmergedTree = false)
            .assertExists()
        compose.onNodeWithText("Parking is unavailable.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Right answer", useUnmergedTree = true).assertExists()
        compose.onNodeWithText("주차 가능", useUnmergedTree = false).assertIsNotEnabled()
        compose.onNodeWithText("Next").performScrollTo().performClick()
        last shouldBe ChallengeIntent.Next
    }

    @Test
    fun `explanation step shows teaching text and is acknowledged without a choice`() {
        var last: ChallengeIntent? = null
        val explain =
            compare.copy(
                activityId = "permission_intro",
                kind = ChallengeKind.EXPLAIN,
                index = 0,
                signs = listOf(ChallengeSign("주차 가능", listOf(ChallengeHighlight(3, 5)))),
                choices = emptyList(),
                question = "Read the permission word",
                explanation = "Allowed and unavailable differ.",
            )
        show(ChallengeState(loading = false, activity = explain)) { last = it }
        compose.onNodeWithText("Allowed and unavailable differ.").assertIsDisplayed()
        compose.onNodeWithText("I’ve read this").performScrollTo().performClick()
        last shouldBe ChallengeIntent.Acknowledge
    }

    @Test
    fun `failed save locks the question and only retry is offered`() {
        var last: ChallengeIntent? = null
        show(ChallengeState(loading = false, activity = compare, error = ChallengeUiError.STORAGE, canRetry = true)) { last = it }
        compose.onNodeWithText("Your answer could not be saved. Nothing was lost. Try again.").assertIsDisplayed()
        compose.onNodeWithText("주차 가능").assertIsNotEnabled()
        compose.onNodeWithText("Try again").performClick()
        last shouldBe ChallengeIntent.Retry
    }

    @Test
    fun `summary reports correct answers and returns to lessons or home`() {
        var last: ChallengeIntent? = null
        var exited = false
        show(ChallengeState(loading = false, summary = ChallengeSummary("s1", "permission", 2, 1)), onExit = { exited = true }) {
            last = it
        }
        compose.onNodeWithText("1 of 2 correct").assertIsDisplayed()
        compose.onNodeWithText("Your card reviews are not affected.").assertIsDisplayed()
        compose.onNodeWithText("Choose another challenge").performScrollTo().performClick()
        last shouldBe ChallengeIntent.Lessons
        compose.onNodeWithText("Back to Home").performScrollTo().performClick()
        exited shouldBe true
    }

    @Test
    fun `at 200 percent text on a short screen every choice and the next action stay reachable`() {
        val action =
            compare.copy(
                kind = ChallengeKind.ACTION,
                question = "You are a visitor at a door with this notice. What should you do?",
                signs = listOf(ChallengeSign("직원 전용", listOf(ChallengeHighlight(3, 5)))),
                choices =
                    listOf(
                        ChallengeOptionUi("other", "Look for a visitor entrance.", false, emptyList()),
                        ChallengeOptionUi("enter", "Use this door as a visitor.", false, emptyList()),
                    ),
                outcome = ChallengeOutcome("other", "other", true, "This door is for staff.", "직원 전용 means staff only."),
            )
        show(ChallengeState(loading = false, activity = action), fontScale = 2f)
        listOf("Look for a visitor entrance.", "Use this door as a visitor.", "This door is for staff.", "Next").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
        textFitsLayout(textStyleOf("You are a visitor at a door with this notice. What should you do?")) shouldBe true
        compose.onNodeWithText("Next").assertIsEnabled()
        compose.onNodeWithText("Correct", useUnmergedTree = true).assert(SemanticsMatcher.keyNotDefined(SemanticsProperties.Disabled))
    }
}
