package app.hannun.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.sp
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultState
import coil3.ImageLoader
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "ja-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class JapaneseLearningTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `a retained answer is masked in the first composition before the language refresh starts`() {
        val previous = CardUi(CardId("a"), Category.DAILY, "화장실", "stale English answer", "a.webp", "a.ogg")
        val next = previous.copy(id = CardId("b"), korean = "출구", meaning = "Exit")
        val view = SessionRules.view(aSession(cardIds = listOf("a", "b")), listOf(anEvent("e", card = "a")))
        val state =
            LearnReducer(listOf(previous, next)).initial(view).state.copy(
                strip =
                    app.hannun.feature.learn
                        .AnswerStrip(previous, app.hannun.core.domain.model.Rating.GOT_IT, 1),
            )
        compose.setContent {
            HannunTheme(japanese = true) {
                LearnScreen(state, {}, ImageLoader.Builder(LocalContext.current).build(), { app.hannun.feature.home.R.drawable.home_cover })
            }
        }
        compose.onNodeWithText("stale English answer").assertDoesNotExist()
        val context =
            androidx.test.core.app.ApplicationProvider
                .getApplicationContext<android.content.Context>()
        compose.onNodeWithText(context.getString(app.hannun.feature.learn.R.string.learn_loading)).assertIsDisplayed()
    }

    @Test
    fun `a queued last answer from the previous language cannot create a mixed language toast`() {
        val messages = mutableListOf<String>()
        val card = CardUi(CardId("a"), Category.DAILY, "화장실", "stale English answer", "a.webp", "a.ogg")
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        compose.setContent {
            HannunTheme(japanese = true) {
                LearnScreen(
                    state,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects =
                        kotlinx.coroutines.flow.flowOf(
                            app.hannun.feature.learn.LearnEffect
                                .LastAnswer(card),
                        ),
                    onGlobalMessage = { messages += it },
                )
            }
        }
        compose.runOnIdle { messages shouldBe emptyList() }
    }

    @Test
    fun `Japanese home headings keep the Japanese line height after screen overrides`() {
        compose.setContent {
            HannunTheme(japanese = true) {
                app.hannun.feature.home.HomeScreen(
                    app.hannun.feature.home.HomeState(
                        summary =
                            app.hannun.core.domain.usecase
                                .HomeSummary(10, 3, 10, 7, 10, null),
                    ),
                    {
                    },
                    {},
                )
            }
        }
        val context =
            androidx.test.core.app.ApplicationProvider
                .getApplicationContext<android.content.Context>()
        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(context.getString(app.hannun.feature.home.R.string.home_title), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val headingStyle = layouts.single().layoutInput.style
        headingStyle.lineHeight shouldBe (headingStyle.fontSize.value * 1.6f).sp
        val overline = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(context.getString(app.hannun.feature.home.R.string.home_overline), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(overline) }
        overline
            .single()
            .layoutInput.style.letterSpacing shouldBe 0.sp
    }

    @Test
    fun `an English fallback is labelled and its answer keeps the English text locale`() {
        val card =
            CardUi(
                CardId("a"),
                Category.DAILY,
                "화장실",
                "English fallback",
                "a.webp",
                "a.ogg",
                contentLanguage = app.hannun.core.domain.model.AppLanguage.EN,
                fellBack = true,
            )
        val initial = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        val state =
            initial.copy(
                strip =
                    app.hannun.feature.learn
                        .AnswerStrip(card, app.hannun.core.domain.model.Rating.GOT_IT, 1),
            )
        compose.setContent {
            HannunTheme(japanese = true) {
                LearnScreen(state, {}, ImageLoader.Builder(LocalContext.current).build(), { app.hannun.feature.home.R.drawable.home_cover })
            }
        }
        compose.onNodeWithText("英語の解説", useUnmergedTree = true).assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("English fallback", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) {
            it(results)
        }
        results
            .single()
            .layoutInput.style.localeList!![0]
            .language shouldBe "en"
    }

    @Test
    fun `Japanese reading can be hidden while the answer stays hidden before rating`() {
        val reading = mutableStateOf(true)
        val card = CardUi(CardId("a"), Category.DAILY, "화장실", "secret answer", "a.webp", "a.ogg", reading = "ファジャンシル")
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        compose.setContent {
            HannunTheme(japanese = true) {
                LearnScreen(state, {
                }, ImageLoader.Builder(LocalContext.current).build(), {
                    app.hannun.feature.home.R.drawable.home_cover
                }, showJapaneseReading = reading.value)
            }
        }
        compose.onNodeWithText("ファジャンシル", useUnmergedTree = true).assertIsDisplayed()
        val korean = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("화장실", useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(korean) }
        korean
            .single()
            .layoutInput.style.localeList!![0]
            .language shouldBe "ko"
        korean
            .single()
            .layoutInput.style.fontFamily shouldBe app.hannun.core.designsystem.HannunKorean
        compose.onNodeWithText("secret answer", useUnmergedTree = true).assertDoesNotExist()
        compose.runOnIdle { reading.value = false }
        compose.onNodeWithText("ファジャンシル", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h800dp-mdpi")
    fun `L10N-21 English hides katakana even if the Japanese preference is enabled`() {
        val card = CardUi(CardId("a"), Category.DAILY, "화장실", "answer", "a.webp", "a.ogg", reading = "ファジャンシル")
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    state,
                    {
                    },
                    ImageLoader
                        .Builder(
                            LocalContext.current,
                        ).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    showJapaneseReading = true,
                )
            }
        }
        compose.onNodeWithText("ファジャンシル", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun `L10N-22 Japanese result heading uses Japanese spacing and line height`() {
        val session = aSession(cardIds = listOf("a"), status = SessionStatus.RESULT_PENDING)
        val view = SessionRules.view(session, listOf(anEvent("e1", card = "a")))
        var buttonLineHeight = 0.sp
        compose.setContent {
            HannunTheme(japanese = true) {
                buttonLineHeight = MaterialTheme.typography.labelLarge.lineHeight
                ResultScreen(ResultState(SessionResult(view, 0, emptyList())), {})
            }
        }
        val context =
            androidx.test.core.app.ApplicationProvider
                .getApplicationContext<android.content.Context>()
        val results = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText(context.getString(app.hannun.feature.result.R.string.result_title), useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        results
            .single()
            .layoutInput.style.letterSpacing shouldBe 0.sp
        results
            .single()
            .layoutInput.style.lineHeight shouldBe
            (
                results
                    .single()
                    .layoutInput.style.fontSize.value * 1.6f
            ).sp
        results
            .single()
            .layoutInput.style.localeList!![0]
            .language shouldBe "ja"
        results
            .single()
            .layoutInput.style.fontFamily shouldBe androidx.compose.ui.text.font.FontFamily.SansSerif
        buttonLineHeight shouldBe 22.4.sp
        listOf(
            context.getString(app.hannun.feature.result.R.string.result_today),
            context.getString(app.hannun.feature.result.R.string.result_reviewed),
            context.resources.getQuantityString(app.hannun.feature.result.R.plurals.result_explored, 1, 1),
            context.getString(app.hannun.feature.result.R.string.result_familiar),
        ).forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(text, useUnmergedTree = true)
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            val style = layouts.single().layoutInput.style
            (kotlin.math.abs(style.lineHeight.value - style.fontSize.value * 1.6f) < 0.01f) shouldBe true
        }
    }
}
