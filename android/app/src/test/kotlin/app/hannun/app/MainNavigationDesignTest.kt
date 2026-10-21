package app.hannun.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.hannun.core.designsystem.HannunTheme
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import app.hannun.feature.home.R as HomeR

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class MainNavigationDesignTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `learning and signs remain peer destinations with persistent selected navigation`(): Unit =
        runBlocking {
            val app = RuntimeEnvironment.getApplication() as HannunApplication
            val container = app.container
            container.settings.update { it.copy(onboarded = true) }
            val guide = app.getString(HomeR.string.home_explore_tab)
            val learn = app.getString(HomeR.string.home_learn_tab)
            compose.setContent { HannunTheme { HannunApp(container) } }
            compose.waitUntil(10000) { compose.onAllNodes(hasText(guide) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(guide).performClick()
            compose.onNodeWithText(guide).assertIsSelected()
            compose.onNodeWithText("Search signs").performTextInput("restroom")
            compose.onNodeWithText(learn).performClick()
            compose.onNodeWithText(learn).assertIsSelected()
            compose.waitUntil(10000) { compose.onAllNodes(hasText(guide) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(guide).performClick()
            compose.onNodeWithText(guide).assertIsSelected()
            compose.waitForIdle()
            compose.onNodeWithText("restroom").assertIsDisplayed()
        }

    @Test
    fun `copy confirmation appears inside the sign detail instead of behind its modal`(): Unit =
        runBlocking {
            val app = RuntimeEnvironment.getApplication() as HannunApplication
            val container = app.container
            container.settings.update { it.copy(onboarded = true) }
            val guide = app.getString(HomeR.string.home_explore_tab)
            compose.setContent { HannunTheme { HannunApp(container) } }
            compose.waitUntil(10000) { compose.onAllNodes(hasText(guide) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText(guide).performClick()
            compose.onNodeWithText("Search signs").performTextInput("restroom")
            compose.waitUntil(10000) { compose.onAllNodesWithText("화장실").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("화장실").performClick()
            compose.onNodeWithText("Copy useful phrase").performClick()
            compose.onNode(hasText("Phrase copied") and hasAnyAncestor(isDialog())).assertIsDisplayed()
        }
}
