package app.hannun.app

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.hannun.core.designsystem.HannunTheme
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
class StartupFailureScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `S00 storage failure offers retry and support without a destructive reset`() {
        var retries = 0
        var contacts = 0
        compose.setContent { HannunTheme { StartupFailureContent(StartupFailure.STORAGE, { retries++ }, { contacts++ }) } }
        compose.onNodeWithText("Contact support").performClick()
        compose.onNodeWithText("Try again").performClick()
        contacts shouldBe 1
        retries shouldBe 1
        compose.onAllNodesWithText("Reset progress").fetchSemanticsNodes().size shouldBe 0
    }
}
