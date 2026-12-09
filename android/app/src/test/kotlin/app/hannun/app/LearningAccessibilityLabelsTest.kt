package app.hannun.app

import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.testing.aSession
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnEffect
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import coil3.ImageLoader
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
class LearningAccessibilityLabelsTest {
    @get:Rule val compose = createComposeRule()

    private fun verify(
        meaning: String,
        japanese: Boolean,
    ) {
        val card = CardUi(CardId("sign"), Category.DAILY, "화장실", meaning, "photo.webp", "audio.ogg", alt = meaning)
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("sign")), emptyList())).state
        compose.setContent {
            HannunTheme(japanese = japanese) {
                LearnScreen(
                    state,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    flowOf(LearnEffect.OpenZoom(card.id)),
                )
            }
        }
        compose
            .onAllNodes(
                hasContentDescription(meaning, substring = true) or hasText(meaning, substring = true),
                useUnmergedTree = true,
            ).assertCountEquals(0)
    }

    @Test
    fun `L10N-31 zoom never exposes the English answer through descriptive photo alt text`() {
        verify("secret meaning", false)
    }

    @Test
    @Config(qualifiers = "ja-w360dp-h800dp-mdpi")
    fun `L10N-31 zoom never exposes the Japanese answer through descriptive photo alt text`() {
        verify("まだ見せない意味", true)
    }
}
