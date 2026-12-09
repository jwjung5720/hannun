package app.hannun.app

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunButton
import app.hannun.core.designsystem.HannunTheme
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rXA-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TextFitAssertionsTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `fit checks accept visible button text and reject actual ellipsis and clipped height`() {
        assertFitChecks()
    }

    @Test
    @Config(qualifiers = "ar-rXB-w360dp-h640dp-mdpi")
    fun `RTL fit checks accept right aligned visible text but still reject clipping`() {
        assertFitChecks()
    }

    private fun assertFitChecks() {
        val labels = mutableListOf<String>()
        compose.setContent {
            HannunTheme {
                val action = stringResource(app.hannun.feature.home.R.string.home_start)
                val title = stringResource(app.hannun.feature.result.R.string.result_title)
                val body = stringResource(app.hannun.feature.settings.R.string.privacy_storage_body)
                val extra = stringResource(app.hannun.feature.home.R.string.home_subtitle)
                labels.clear()
                labels += listOf(action, title, body, extra)
                Column {
                    HannunButton(action, {})
                    Text(title, Modifier.width(30.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(body, Modifier.width(200.dp).height(10.dp))
                    Text(extra, Modifier.width(30.dp), maxLines = 1, overflow = TextOverflow.Visible)
                }
            }
        }
        val results =
            labels.map { text ->
                val layouts = mutableListOf<TextLayoutResult>()
                compose
                    .onNodeWithText(
                        text,
                        useUnmergedTree = true,
                    ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                textFitsLayout(layouts.single())
            }
        results shouldBe listOf(true, false, false, false)
    }
}
