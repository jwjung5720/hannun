package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.printToString
import androidx.lifecycle.Lifecycle
import app.hannun.core.data.content.AssetPackSource
import app.hannun.core.data.content.PackSource
import app.hannun.core.data.content.PackValidator
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.AudioClip
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.port.AudioPlayer
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class HomeNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `missed only practice and tomorrow review follow the same card through native navigation`() {
        val clock =
            app.hannun.core.testing
                .FakeClock()
        val root = AppContainer(compose.activity, testPublishedSource(), clock = clock)
        runBlocking { root.settings.update { it.copy(onboarded = true, selectedCategory = "FOOD") } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 1")
        compose.onNodeWithText("Again").performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("Practice missed signs (1)")
        compose.onNodeWithText("Practice missed signs (1)").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("1 / 1")
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.mode shouldBe
            app.hannun.core.domain.model.SessionMode.PRACTICE
        compose.onNode(hasText("Again") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("You explored 1 sign.")
        clock.advance(java.time.Duration.ofDays(1))
        compose.onNodeWithText("Back to Home").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("1 review waiting")
        compose.onNodeWithContentDescription("Review 1 signs").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("1 / 1")
        runBlocking {
            root.learningStore.transaction { it.openSession() }!!.let {
                it.mode shouldBe app.hannun.core.domain.model.SessionMode.REVIEW
                it.orderedCardIds shouldBe
                    listOf(
                        app.hannun.core.domain.model
                            .CardId("takeout"),
                    )
            }
        }
    }

    @Test
    fun `E2E-03 result undo reopens learning and leaving the second result completes the session`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true, selectedCategory = "FOOD") } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 1")
        val id = runBlocking { root.learningStore.transaction { it.openSession()!!.id } }
        compose.onNodeWithText("Again").performClick()
        waitFor("Practice complete")
        waitFor("Practice missed signs (1)")
        compose.onNodeWithText("Practice missed signs (1)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Undo last swipe").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("1 / 1")
        compose.waitUntil(15_000) { compose.onAllNodes(hasText("Got it") and hasClickAction()).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Got it") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("Practice complete")
        waitFor("Back to Home")
        compose.onNodeWithText("Back to Home").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("Practice again")
        runBlocking {
            root.learningStore.transaction { tx ->
                tx.session(id)!!.status shouldBe SessionStatus.COMPLETED
                tx.session(id)!!.undoableEventId shouldBe null
                tx.events(id).count { it.isValid } shouldBe 1
                tx.openSession() shouldBe null
            }
        }
    }

    @Test
    fun `E2E-01 ten mixed ratings reach a matching persisted result`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        repeat(10) { index ->
            waitFor("${index + 1} / 10")
            val label = if (index % 2 == 0) "Got it" else "Again"
            compose.onNode(hasText(label) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) { it() }
        }
        waitFor("You explored 10 signs.")
        runBlocking {
            root.learningStore.transaction { tx ->
                val session = tx.openSession()!!
                session.status shouldBe SessionStatus.RESULT_PENDING
                tx.events(session.id).count { it.isValid } shouldBe 10
                tx.events(session.id).count { it.isValid && it.rating == app.hannun.core.domain.model.Rating.AGAIN } shouldBe 5
            }
        }
    }

    @Test
    fun `UI-24 result back finalizes before returning home and practice again starts a new session`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true, selectedCategory = "FOOD") } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 1")
        compose.onNodeWithText("Got it").performClick()
        waitFor("You explored 1 sign.")
        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Practice again")
        runBlocking { root.learningStore.transaction { it.openSession() } } shouldBe null
        compose.onNodeWithText("Practice again").performScrollTo().performSemanticsAction(SemanticsActions.OnClick) { it() }
        waitFor("1 / 1")
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.mode shouldBe
            app.hannun.core.domain.model.SessionMode.PRACTICE
    }

    @Test
    fun `UI-19 undo restores the previous card and removes its answer without another rating`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        compose.onNodeWithText("Got it").performClick()
        waitFor("2 / 10")
        compose.onNodeWithContentDescription("Undo last rating").performClick()
        waitFor("1 / 10")
        compose.onNodeWithContentDescription("Listen to the previous sign").assertDoesNotExist()
        runBlocking {
            root.learningStore.transaction { tx ->
                val session = tx.openSession()!!
                tx.events(session.id).count { it.isValid } shouldBe 0
                session.undoableEventId shouldBe null
            }
        }
    }

    @Test
    fun `listening to the previous answer makes the current audio button stop rather than replace playback`() {
        val audio = RecordingAudio()
        val root = AppContainer(compose.activity, testPublishedSource(), audioFactory = { audio })
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        compose.onNodeWithText("Got it").performClick()
        waitFor("2 / 10")
        compose.onNodeWithContentDescription("Listen to the previous sign").performClick()
        val controls = compose.onAllNodes(hasContentDescription("Listen") or hasContentDescription("Stop audio"))
        controls[controls.fetchSemanticsNodes().lastIndex].performClick()
        audio.state.value.status shouldBe AudioStatus.IDLE
        audio.played.size shouldBe 1
    }

    @Test
    fun `opening the previous answer example stops its audio before showing the dialog`() {
        val audio = RecordingAudio()
        val root = AppContainer(compose.activity, testPublishedSource(), audioFactory = { audio })
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        compose.onNodeWithText("Got it").performClick()
        waitFor("2 / 10")
        compose.onNodeWithContentDescription("Listen to the previous sign").performClick()
        val meaning =
            runBlocking {
                root.content
                    .cards(AppLanguage.EN)
                    .single { it.card.id == audio.played.single().cardId }
                    .content.translation.meaning
            }
        compose.onNodeWithText(meaning).performClick()
        waitFor("Use it out there")
        audio.state.value.status shouldBe AudioStatus.IDLE
    }

    @Test
    fun `AUD-03 backgrounding stops audio and UI-18 leaving releases the native player`() {
        val audio = RecordingAudio()
        val root = AppContainer(compose.activity, testPublishedSource(), audioFactory = { audio })
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        compose.onNodeWithContentDescription("Listen").performClick()
        compose.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        audio.state.value.status shouldBe AudioStatus.IDLE
        compose.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        waitFor("1 / 10")
        audio.state.value.status shouldBe AudioStatus.IDLE
        compose.onNodeWithContentDescription("Listen").performClick()
        compose.onNodeWithContentDescription("Save and leave session").performClick()
        waitFor("Save and leave?")
        audio.state.value.status shouldBe AudioStatus.IDLE
        compose.onNodeWithText("Save & leave").performClick()
        waitFor("Pick up where you left off.")
        compose.waitForIdle()
        audio.closed shouldBe 1
    }

    @Test
    fun `AUD-02 learning playback stops on rating and exposes a stop control while playing`() {
        val audio = RecordingAudio()
        val root = AppContainer(compose.activity, testPublishedSource(), audioFactory = { audio })
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        compose.onNodeWithContentDescription("Listen").performClick()
        compose.onNodeWithContentDescription("Stop audio").performClick()
        audio.state.value.status shouldBe AudioStatus.IDLE
        compose.onNodeWithContentDescription("Listen").performClick()
        compose.onNodeWithText("Got it").performClick()
        audio.state.value.status shouldBe AudioStatus.IDLE
        audio.played.size shouldBe 2
    }

    private class RecordingAudio : AudioPlayer {
        override val state = MutableStateFlow(AudioState())
        val played = mutableListOf<AudioClip>()
        var closed = 0

        override fun play(clip: AudioClip) {
            played += clip
            state.value = AudioState(AudioStatus.PLAYING, clip.cardId)
        }

        override fun stop() {
            state.value = AudioState()
        }

        override suspend fun prefetch(clip: AudioClip) {}

        override fun close() {
            closed++
            stop()
        }
    }

    @Test
    fun `UI-07 the last answer toast survives navigation to the result screen`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true, selectedCategory = "FOOD") } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 1")
        compose.onNodeWithText("Got it").performClick()
        waitFor("Practice complete")
        compose.onNodeWithText("포장 · Takeout / to go").assertIsDisplayed()
    }

    @Test
    fun `E2E-02 rating undo rerating and resume preserve progress through the home confirmation`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        val session = runBlocking { root.learningStore.transaction { it.openSession() } }!!
        session.status shouldBe SessionStatus.ACTIVE
        session.orderedCardIds.size shouldBe 10
        compose.onNodeWithText("Got it").performClick()
        waitFor("2 / 10")
        compose.onNodeWithContentDescription("Undo last rating").performClick()
        waitFor("1 / 10")
        compose.onNodeWithText("Again").performClick()
        waitFor("2 / 10")
        compose.onNodeWithContentDescription("Save and leave session").performClick()
        waitFor("Save and leave?")
        compose.onNodeWithText("Save & leave").performClick()
        waitFor("Pick up where you left off.")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("Start a new session?")
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.id shouldBe session.id
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        waitFor("2 / 10")
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.id shouldBe session.id
        compose.onNodeWithContentDescription("Undo last rating").assertIsNotEnabled()
        runBlocking { root.learningStore.transaction { it.events(session.id).count { event -> event.isValid } } } shouldBe 1
    }

    private fun waitFor(text: String) {
        try {
            compose.waitUntil(timeoutMillis = 15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Waiting for '$text': ${compose.onRoot().printToString()}", failure)
        }
    }

    /** Only this in-memory test fixture is marked published; production assets remain drafts. */
    private fun testPublishedSource(): PackSource {
        val original = AssetPackSource(compose.activity.assets)
        val cards = JSONObject(original.read("cards.json", PackValidator.MAX_FILE).toString(Charsets.UTF_8))
        val rows = cards.getJSONArray("cards")
        repeat(rows.length()) { index ->
            rows
                .getJSONObject(index)
                .getJSONObject("l10n")
                .getJSONObject("en")
                .put("status", "published")
                .put("reviewed_by", "test-only-reviewer")
                .put("reviewed_at", "2026-10-17")
        }
        val bytes = cards.toString().toByteArray()
        val manifest = JSONObject(original.read("manifest.json", PackValidator.MAX_MANIFEST).toString(Charsets.UTF_8))
        manifest
            .getJSONObject("files")
            .getJSONObject("cards.json")
            .put("size", bytes.size)
            .put("sha256", MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) })
        val overrides = mapOf("cards.json" to bytes, "manifest.json" to manifest.toString().toByteArray())
        return object : PackSource {
            override fun read(
                path: String,
                limit: Long,
            ): ByteArray = overrides[path] ?: original.read(path, limit)
        }
    }
}
