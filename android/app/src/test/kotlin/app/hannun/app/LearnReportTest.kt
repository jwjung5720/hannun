package app.hannun.app

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.ReportDraft
import app.hannun.core.domain.port.ReportActions
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.testing.aSession
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnEffect
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.learn.ReportContext
import coil3.ImageLoader
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LearnReportTest {
    @get:Rule val compose = createComposeRule()
    private val card = CardUi(CardId("sign-a"), Category.DAILY, "표지", "Sign", "a.webp", "a.ogg", revision = 7)
    private val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("sign-a")), emptyList())).state
    private val actions = RecordingReports()

    private fun show(email: String? = null) {
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    state,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects = flowOf(LearnEffect.OpenReport(card.id)),
                    reportContext = ReportContext("0.1-test", "pack-test", "en", email),
                    reportActions = actions,
                )
            }
        }
    }

    @Test
    fun `UI-23 the default preview copies a reference only after an issue is selected`() {
        show()
        compose.onNodeWithText("Problem details").assertIsDisplayed()
        compose.onNodeWithText("Choose an issue to copy its details. Nothing is sent automatically.").assertIsDisplayed()
        compose.onNodeWithText("Report a problem").assertDoesNotExist()
        compose.onNodeWithText("Copy details").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Wrong meaning").performScrollTo().performClick()
        compose.onNodeWithText("Copy details").performScrollTo().performClick()
        actions.copied!!.contains("sign-a") shouldBe true
        actions.copied!!.contains("pack-test") shouldBe true
        actions.copied!!.contains("Wrong meaning") shouldBe true
        actions.drafts.size shouldBe 0
        compose.onNodeWithText("Details copied.").assertIsDisplayed()
    }

    @Test
    fun `UI-22 a missing email app keeps the address and report available to copy`() {
        show("help+test@example.invalid")
        compose.onNodeWithText("Report a problem").assertIsDisplayed()
        compose.onNodeWithText("Problem details").assertDoesNotExist()
        compose.onNodeWithText("Create email").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Audio issue").performScrollTo().performClick()
        compose.onNodeWithText("Create email").performScrollTo().performClick()
        compose.onNodeWithText("No email app is available. Copy the address and details below.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Copy details").performScrollTo().performClick()
        actions.copied!!.contains("help+test@example.invalid") shouldBe true
        actions.drafts
            .single()
            .body
            .contains("Audio issue") shouldBe true
    }

    private class RecordingReports : ReportActions {
        var copied: String? = null
        val drafts = mutableListOf<ReportDraft>()

        override fun openEmail(draft: ReportDraft): Boolean {
            drafts += draft
            return false
        }

        override fun copyDetails(text: String): Boolean {
            copied = text
            return true
        }
    }
}
