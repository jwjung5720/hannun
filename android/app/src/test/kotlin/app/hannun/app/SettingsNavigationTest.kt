package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.testing.aProgress
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `manual checking without a deployment keeps offline learning and settings available`() {
        val root = AppContainer(compose.activity)
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Find your way.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.onNodeWithText("Check for updates").performScrollTo().performClick()
        val message = "Updates are not available yet. You can keep learning offline."
        compose.waitUntil(15_000) { compose.onAllNodesWithText(message).fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Try update again").performScrollTo().performClick()
        compose.onNodeWithContentDescription("Back").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Find your way.").fetchSemanticsNodes().isNotEmpty() }
        runBlocking {
            root.settings.values
                .first()
                .onboarded shouldBe true
        }
    }

    @Test
    fun `REP-03 resetting through settings deletes learning tables and preserves settings and content`() {
        val root = AppContainer(compose.activity)
        val session = aSession(cardIds = listOf("restroom"))
        runBlocking {
            root.settings.update { it.copy(onboarded = true, selectedCategory = "FOOD", appLanguage = "en") }
            root.learningStore.transaction {
                it.saveSession(session)
                it.saveProgress(aProgress("restroom"))
                it.saveEvent(anEvent("rating", session.id, "restroom"))
            }
        }
        val preferences = runBlocking { root.settings.values.first() }
        val version = runBlocking { root.content.version() }
        compose.setContent { HannunTheme { HannunApp(root) } }
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Find your way.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithContentDescription("Settings").performClick()
        compose.waitUntil(15_000) { compose.onAllNodesWithText("Reset progress").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Reset progress").performScrollTo().performClick()
        compose.onNodeWithText("Reset").performClick()
        compose.waitUntil(15_000) {
            compose
                .onAllNodesWithText(
                    "Your progress has been reset. Your settings and signs are still here.",
                ).fetchSemanticsNodes()
                .isNotEmpty()
        }
        runBlocking {
            root.learningStore.transaction {
                it.allProgress() shouldBe emptyMap()
                it.session(session.id) shouldBe null
                it.events(session.id) shouldBe emptyList()
            }
            root.settings.values.first() shouldBe preferences
            root.content.version() shouldBe version
        }
    }
}
