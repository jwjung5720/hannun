package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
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
class ChallengeNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `home opens debug draft challenges whose answers persist apart from card reviews`() {
        val root =
            AppContainer(
                compose.activity,
                clock =
                    app.hannun.core.testing
                        .FakeClock(),
                showPausedFeatures = true,
            )
        runBlocking { root.settings.update { it.copy(onboarded = true) } }
        compose.setContent { HannunTheme { HannunApp(root) } }
        waitFor("Sign challenges")
        compose.onNodeWithText("Sign challenges").performScrollTo().performClick()
        waitFor("Allowed or not")
        compose.onAllNodesWithText("Start")[0].performScrollTo().performClick()
        waitFor("Read the permission word")
        click("I’ve read this")
        click("Next")
        waitFor("Which sign says parking is allowed?")
        compose.onNodeWithText("Correct").assertDoesNotExist()
        click("주차 가능")
        waitFor("Correct")
        compose.onNodeWithText("Parking is allowed.").performScrollTo().assertIsDisplayed()

        val saved =
            runBlocking {
                root.challengeStore.transaction { tx ->
                    val session = tx.latestSession()!!
                    session.cursor to tx.attempts(session.id).map { it.activityId to it.correct }.toSet()
                }
            }
        saved shouldBe (1 to setOf("permission_intro" to null, "permission_compare" to true))
        runBlocking { root.learningStore.transaction { it.openSession() } } shouldBe null

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        waitFor("Pick up where you left off")
        click("Continue")
        waitFor("Parking is allowed.")
    }

    private fun click(text: String) {
        waitFor(text)
        compose
            .onNode(hasText(text) and hasClickAction() and isEnabled(), useUnmergedTree = false)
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
