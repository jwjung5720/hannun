package app.hannun.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import app.hannun.feature.result.ResultIntent
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultState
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
class ResultScreenTest {
    @get:Rule val compose = createComposeRule()
    private val session = aSession(status = SessionStatus.RESULT_PENDING, undoableEventId = "e3")
    private val view =
        SessionRules.view(
            session,
            listOf(
                anEvent("e1", card = "c1"),
                anEvent("e2", card = "c2"),
                anEvent("e3", card = "c3", rating = Rating.AGAIN),
            ),
        )

    @Test
    fun `result shows counts missed practice and home and dispatches undo`() {
        var last: ResultIntent? = null
        compose.setContent { HannunTheme { ResultScreen(ResultState(SessionResult(view, 0, view.missedCardIds)), { last = it }) } }
        compose.onNodeWithText("03").assertIsDisplayed()
        compose.onNodeWithText("You explored 3 signs.").assertIsDisplayed()
        compose.onNodeWithText("Practice missed signs (1)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Next session").assertDoesNotExist()
        compose.onNodeWithText("Undo last swipe").performScrollTo().performClick()
        last shouldBe ResultIntent.Undo
    }

    @Test
    fun `a pending transaction locks every result action`() {
        compose.setContent { HannunTheme { ResultScreen(ResultState(SessionResult(view, 1, view.missedCardIds), busy = true), {}) } }
        compose.onNodeWithText("Next session").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Back to Home").performScrollTo().assertIsNotEnabled()
        compose.onNodeWithText("Undo last swipe").performScrollTo().assertIsNotEnabled()
    }
}
