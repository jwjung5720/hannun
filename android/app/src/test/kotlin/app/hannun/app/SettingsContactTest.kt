package app.hannun.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
import app.hannun.core.domain.model.ReportDraft
import app.hannun.core.domain.port.ReportActions
import app.hannun.feature.settings.ContactDialog
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsContactTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `an unconfigured support address copies useful details without inventing an email destination`() {
        var copied: String? = null
        val actions =
            object : ReportActions {
                override fun openEmail(draft: ReportDraft): Boolean = error("No support address is configured")

                override fun copyDetails(text: String): Boolean {
                    copied = text
                    return true
                }
            }
        compose.setContent { HannunTheme { ContactDialog("0.1-test", "base-1", AppLanguage.EN, null, actions, {}) } }
        compose.onNodeWithText("Create email").assertDoesNotExist()
        compose.onNodeWithText("Copy app details").performClick()
        val details = requireNotNull(copied)
        details.contains("0.1-test") shouldBe true
        details.contains("base-1") shouldBe true
        compose.onNodeWithText("App details copied.").assertIsDisplayed()
    }

    @Test
    fun `clipboard failure leaves app details available for manual selection`() {
        val actions =
            object : ReportActions {
                override fun openEmail(draft: ReportDraft) = false

                override fun copyDetails(text: String) = false
            }
        compose.setContent { HannunTheme { ContactDialog("0.1-test", null, AppLanguage.EN, null, actions, {}) } }
        compose.onNodeWithText("Copy app details").performClick()
        compose.onNodeWithText("Copying was not available. Select the details above to copy them.").assertIsDisplayed()
        compose.onNodeWithText("App version: 0.1-test\nLanguage: en").assertIsDisplayed()
    }
}
