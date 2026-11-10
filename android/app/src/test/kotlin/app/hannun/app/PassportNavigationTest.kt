package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.printToString
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.DiscoveryMode
import io.kotest.matchers.shouldBe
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
class PassportNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `home records a guessed find in Room without touching card reviews`() {
        // Same draft-card decoration as the debug app; release has no installed cards yet.
        val source =
            app.hannun.core.data.content
                .AssetPackSource(compose.activity.assets)
        val root =
            AppContainer(
                compose.activity,
                clock =
                    app.hannun.core.testing
                        .FakeClock(),
                showPausedFeatures = true,
                contentDecorator = { production ->
                    DebugDraftContentRepository(
                        production,
                        app.hannun.core.data.content.PackLoader(
                            source,
                            app.hannun.core.data.content
                                .PackValidator(BuildConfig.VERSION_CODE, strictLocales = false),
                            kotlinx.coroutines.Dispatchers.IO,
                        ),
                        source,
                    )
                },
            )
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        click("My sign passport")
        click("Record a sign")
        click("Continue without a photo")
        click("출구")
        click("Guess first")
        waitFor("What does it mean?")
        val answer =
            runBlocking {
                root.content
                    .catalog(app.hannun.core.domain.model.AppLanguage.EN)
                    .cards
                    .first { it.card.id.value == "exit" }
                    .content.translation.meaning
            }
        click(answer)
        waitFor("Correct")
        click("Save to passport")
        waitFor("Your finds")
        waitFor("Guessed first · correct")
        val saved = runBlocking { root.discoveries.list().valueOrNull()!! }
        saved.single().cardId.value shouldBe "exit"
        saved.single().mode shouldBe DiscoveryMode.GUESSED
        runBlocking { root.learningStore.transaction { it.openSession() } } shouldBe null
    }

    private fun click(text: String) {
        // Actions stay disabled while the screen loads or saves; wait for the enabled control itself.
        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                compose.onAllNodes(hasText(text) and hasClickAction() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Waiting for enabled '$text': ${compose.onRoot().printToString()}", failure)
        }
        compose
            .onNode(hasText(text) and hasClickAction() and isEnabled())
            .performScrollTo()
            .performClick()
    }

    private fun waitFor(text: String) {
        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                compose.onAllNodes(hasText(text), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Waiting for '$text': ${compose.onRoot().printToString()}", failure)
        }
    }
}
