package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
    fun `home starts a persisted session and returns through resume confirmation`() {
        val root = AppContainer(compose.activity, testPublishedSource())
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Start learning")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("1 / 10")
        val session = runBlocking { root.learningStore.transaction { it.openSession() } }!!
        session.status shouldBe SessionStatus.ACTIVE
        session.orderedCardIds.size shouldBe 10
        compose.onNodeWithContentDescription("Save and leave session").performClick()
        waitFor("Save and leave?")
        compose.onNodeWithText("Save & leave").performClick()
        waitFor("Pick up where you left off.")
        compose.onNodeWithText("Start learning").performScrollTo().performClick()
        waitFor("Start a new session?")
        compose.onNodeWithText("Cancel").performClick()
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.id shouldBe session.id
        compose.onNodeWithText("Continue").performScrollTo().performClick()
        waitFor("1 / 10")
        runBlocking { root.learningStore.transaction { it.openSession() } }!!.id shouldBe session.id
    }

    private fun waitFor(text: String) {
        compose.waitUntil(timeoutMillis = 15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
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
