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
class GlanceNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `home runs a timed glance round and stores it apart from card reviews`() {
        val source =
            app.hannun.core.data.content
                .AssetPackSource(compose.activity.assets)
        val root =
            AppContainer(
                compose.activity,
                clock =
                    app.hannun.core.testing
                        .FakeClock(),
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
        click("Glance training")
        click("Start")
        waitFor("What did the sign mean?")
        compose
            .onAllNodes(hasClickAction() and isEnabled())
            .fetchSemanticsNodes()
            .size
            .let { (it >= 4) shouldBe true }
        // Choices are seeded by a random session ID, so pick whichever meaning is on screen.
        val meanings =
            runBlocking {
                root.content
                    .catalog(app.hannun.core.domain.model.AppLanguage.EN)
                    .cards
                    .map { it.content.translation.meaning }
                    .toSet()
            }
        val shown =
            compose
                .onAllNodes(hasClickAction() and isEnabled())
                .fetchSemanticsNodes()
                .flatMap { node ->
                    node.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.Text) { emptyList() }.map { it.text }
                }.first { it in meanings }
        click(shown)
        waitFor("Next time:", substring = true)
        val trial =
            runBlocking {
                root.glance
                    .history()
                    .valueOrNull()!!
                    .single()
            }
        trial.exposureMs shouldBe 1000
        (trial.shownMs >= 1000) shouldBe true
        runBlocking { root.learningStore.transaction { it.openSession() } } shouldBe null
    }

    private fun click(text: String) {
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

    private fun waitFor(
        text: String,
        substring: Boolean = false,
    ) {
        try {
            compose.waitUntil(timeoutMillis = 15_000) {
                compose.onAllNodes(hasText(text, substring = substring), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (failure: androidx.compose.ui.test.ComposeTimeoutException) {
            throw AssertionError("Waiting for '$text': ${compose.onRoot().printToString()}", failure)
        }
    }
}
