package app.hannun.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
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
class OnboardingNavigationTest {
    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(text: String) {
        compose.waitUntil(15000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun `UI-29 activity recreation resumes saved step and completion opens home`(): Unit =
        runBlocking {
            waitFor("Continue")
            compose.onNodeWithText("Continue").performClick()
            waitFor("Read. Choose.\nSee the meaning.")
            compose.activityRule.scenario.recreate()
            waitFor("Read. Choose.\nSee the meaning.")
            compose.onNodeWithText("Continue").performClick()
            waitFor("Let’s start")
            compose.onNodeWithText("Let’s start").performClick()
            waitFor("Find your way.")
            compose.onNodeWithContentDescription("Settings").performClick()
            waitFor("View introduction")
            compose.onNodeWithText("View introduction").assertIsDisplayed()
            (compose.activity.application as HannunApplication)
                .container.settings.values
                .first()
                .onboarded shouldBe true
            compose.onNodeWithText("View introduction").performClick()
            waitFor("A little Korean\nfor the road.")
            compose.onNodeWithText("Skip").performClick()
            waitFor("Find your way.")
            val activity = compose.activity
            compose.runOnUiThread { activity.onBackPressedDispatcher.onBackPressed() }
            compose.waitUntil(5000) { activity.isFinishing }
        }
}
