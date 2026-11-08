package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.DiscoveryMode
import app.hannun.core.domain.model.MissionId
import app.hannun.core.testing.aDiscovery
import app.hannun.feature.passport.DeleteRequest
import app.hannun.feature.passport.GuessOption
import app.hannun.feature.passport.MissionUi
import app.hannun.feature.passport.PassportCard
import app.hannun.feature.passport.PassportEntry
import app.hannun.feature.passport.PassportIntent
import app.hannun.feature.passport.PassportScreen
import app.hannun.feature.passport.PassportState
import app.hannun.feature.passport.RecordDraft
import app.hannun.feature.passport.RecordStep
import app.hannun.feature.passport.Reveal
import app.hannun.feature.passport.WordOption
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
class PassportScreenTest {
    @get:Rule val compose = createComposeRule()

    private val exit = PassportCard(CardId("exit"), "출구", "Way out", "Follow it to leave the station.", AppLanguage.EN, true)
    private val base = PassportState(loading = false, available = true)

    @Test
    fun `photo from a retired sign never announces its internal file name`() {
        compose.setContent {
            HannunTheme {
                PassportScreen(
                    base.copy(entries = listOf(PassportEntry(aDiscovery("missing", photo = "internal-photo.jpg"), null))),
                    {},
                    {},
                    {},
                    {},
                    photo = { _, description, modifier -> Box(modifier.semantics { contentDescription = description }) },
                )
            }
        }
        compose.onNodeWithContentDescription("Your sign photo").assertExists()
        compose.onNodeWithContentDescription("Your photo of internal-photo.jpg").assertDoesNotExist()
    }

    @Test
    fun `unidentified photo has a neutral description until a Korean word is picked`() {
        val state = mutableStateOf(base.copy(draft = RecordDraft("r", RecordStep.WORD, photo = "p.jpg")))
        compose.setContent {
            HannunTheme {
                PassportScreen(state.value, {}, {}, {}, {}, photo = { _, description, modifier ->
                    Box(modifier.semantics { contentDescription = description })
                })
            }
        }
        compose.onNodeWithContentDescription("Your sign photo").assertExists()
        compose.onNodeWithContentDescription("Your photo of ").assertDoesNotExist()
        state.value = state.value.copy(picked = WordOption(CardId("exit"), "출구"))
        compose.onNodeWithContentDescription("Your photo of 출구").assertExists()
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h640dp-mdpi")
    fun `unidentified photo description is localized in Japanese`() {
        compose.setContent {
            HannunTheme(japanese = true) {
                PassportScreen(base.copy(draft = RecordDraft("r", RecordStep.WORD, photo = "p.jpg")), {}, {}, {}, {}, photo = {
                    _,
                    description,
                    modifier,
                    ->
                    Box(modifier.semantics { contentDescription = description })
                })
            }
        }
        compose.onNodeWithContentDescription("追加した看板の写真").assertExists()
    }

    private fun show(
        state: PassportState,
        fontScale: Float = 1f,
        onIntent: (PassportIntent) -> Unit = {},
    ) {
        compose.setContent {
            HannunTheme {
                CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                    PassportScreen(state, onIntent, {}, {}, {})
                }
            }
        }
    }

    private fun announcedAsKorean(text: String): Boolean =
        compose
            .onAllNodesWithText(text, useUnmergedTree = true)[0]
            .fetchSemanticsNode()
            .config[SemanticsProperties.Text]
            .any { line ->
                line.spanStyles.any {
                    it.item.localeList
                        ?.get(0)
                        ?.language == "ko" &&
                        it.end == text.length
                }
            }

    @Test
    fun `overview shows missions, finds with their check mode and Korean read as Korean`() {
        var last: PassportIntent? = null
        show(
            base.copy(
                missions = listOf(MissionUi(MissionId.SUBWAY, listOf(WordOption(CardId("exit"), "출구")), setOf(CardId("exit")), true)),
                entries =
                    listOf(
                        PassportEntry(aDiscovery("d1", mode = DiscoveryMode.GUESSED, guessedCorrectly = true, note = "Exit 3"), exit),
                    ),
            ),
        ) { last = it }
        compose.onNodeWithText("Find your way in the subway").assertIsDisplayed()
        compose.onNodeWithText("Complete").assertIsDisplayed()
        compose.onNodeWithText("Way out").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Guessed first · correct").performScrollTo().assertIsDisplayed()
        announcedAsKorean("출구") shouldBe true
        compose.onNodeWithText("Record a sign").performClick()
        last shouldBe PassportIntent.StartRecord
    }

    @Test
    fun `without installed signs recording is unavailable`() {
        show(base.copy(available = false))
        compose.onNodeWithText("The sign guide is not available yet, so nothing can be recorded.").assertIsDisplayed()
        compose.onNodeWithText("Record a sign").assertDoesNotExist()
    }

    @Test
    fun `word step lists Korean only and picking dispatches the card`() {
        var last: PassportIntent? = null
        show(base.copy(draft = RecordDraft("r", RecordStep.WORD), words = listOf(WordOption(CardId("exit"), "출구")))) { last = it }
        compose.onNodeWithText("Which Korean did you see?").assertIsDisplayed()
        compose.onNodeWithText("Way out").assertDoesNotExist()
        compose.onNodeWithText("출구").performClick()
        last shouldBe PassportIntent.PickWord(CardId("exit"))
    }

    @Test
    fun `reading a photo is an explicit action with a privacy note and its finds are Korean choices`() {
        var last: PassportIntent? = null
        val word =
            base.copy(
                draft = RecordDraft("r", RecordStep.WORD, photo = "p.jpg"),
                canRead = true,
                words = listOf(WordOption(CardId("exit"), "출구")),
            )
        val state = androidx.compose.runtime.mutableStateOf(word)
        compose.setContent { HannunTheme { PassportScreen(state.value, { last = it }, {}, {}, {}) } }
        compose.onNodeWithText("Find Korean in this photo").performScrollTo().performClick()
        last shouldBe PassportIntent.FindInPhoto
        compose
            .onNodeWithText(
                "Text is read on this phone. Google ML Kit may send anonymous diagnostics such as device model and errors, not your photo.",
            ).performScrollTo()
            .assertIsDisplayed()
        state.value = word.copy(readFinished = true, suggestions = listOf(WordOption(CardId("exit"), "출구")))
        compose.onNodeWithText("Found in your photo").assertIsDisplayed()
        compose.onAllNodesWithText("출구")[0].performClick()
        last shouldBe PassportIntent.PickWord(CardId("exit"))
        state.value = word.copy(readFinished = true)
        compose.onNodeWithText("No Korean from the guide was found. Pick it from the list.").assertIsDisplayed()
    }

    @Test
    fun `without a photo or a reader the find action is not offered`() {
        val state = androidx.compose.runtime.mutableStateOf(base.copy(draft = RecordDraft("r", RecordStep.WORD), canRead = true))
        compose.setContent { HannunTheme { PassportScreen(state.value, {}, {}, {}, {}) } }
        compose.onNodeWithText("Find Korean in this photo").assertDoesNotExist()
        state.value = base.copy(draft = RecordDraft("r", RecordStep.WORD, photo = "p.jpg"), canRead = false)
        compose.onNodeWithText("Find Korean in this photo").assertDoesNotExist()
    }

    @Test
    fun `guess step shows meanings without any verdict`() {
        var last: PassportIntent? = null
        show(
            base.copy(
                draft = RecordDraft("r", RecordStep.GUESS, cardId = CardId("exit"), guessing = true),
                picked = WordOption(CardId("exit"), "출구"),
                guesses =
                    listOf(
                        GuessOption(CardId("exit"), "Way out", AppLanguage.EN),
                        GuessOption(CardId("takeout"), "To go", AppLanguage.EN),
                    ),
            ),
        ) { last = it }
        compose.onNodeWithText("출구").assertIsDisplayed()
        compose.onNodeWithText("Correct").assertDoesNotExist()
        compose.onNodeWithText("To go").performClick()
        last shouldBe PassportIntent.Guess(CardId("takeout"))
    }

    @Test
    fun `a wrong guess is announced politely with the guess and can be saved`() {
        var last: PassportIntent? = null
        show(
            base.copy(
                draft = RecordDraft("r", RecordStep.REVEAL, cardId = CardId("exit"), guessing = true, guess = CardId("takeout")),
                picked = WordOption(CardId("exit"), "출구"),
                reveal = Reveal(exit, GuessOption(CardId("takeout"), "To go", AppLanguage.EN), false),
            ),
        ) { last = it }
        compose.onNodeWithText("Not this time", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Your guess: To go", useUnmergedTree = true).assertExists()
        compose.onNode(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)).assertExists()
        compose.onNodeWithText("Save to passport").performScrollTo().performClick()
        last shouldBe PassportIntent.Save
    }

    @Test
    fun `deleting asks for confirmation`() {
        var last: PassportIntent? = null
        show(base.copy(entries = listOf(PassportEntry(aDiscovery("d1"), exit)), delete = DeleteRequest.One("d1"))) { last = it }
        compose.onNodeWithText("Delete this record?").assertIsDisplayed()
        compose.onAllNodesWithText("Delete").let { nodes ->
            nodes[nodes.fetchSemanticsNodes().size - 1].performClick()
        }
        last shouldBe PassportIntent.ConfirmDelete
    }

    @Test
    fun `at 200 percent the photo step and the save step stay reachable`() {
        show(base.copy(draft = RecordDraft("r", RecordStep.PHOTO)), fontScale = 2f)
        listOf("Take a photo", "Choose a photo", "Continue without a photo", "Cancel").forEach {
            try {
                compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
            } catch (failure: AssertionError) {
                throw AssertionError("$it: ${compose.onRoot().printToString()}", failure)
            }
        }
    }

    @Test
    fun `at 200 percent the revealed meaning and save stay reachable`() {
        show(
            base.copy(
                draft = RecordDraft("r", RecordStep.REVEAL, cardId = CardId("exit")),
                picked = WordOption(CardId("exit"), "출구"),
                reveal = Reveal(exit, null, null),
            ),
            fontScale = 2f,
        )
        listOf("Way out", "Follow it to leave the station.", "Save to passport").forEach {
            compose.onNodeWithText(it).performScrollTo().assertIsDisplayed()
        }
    }
}
