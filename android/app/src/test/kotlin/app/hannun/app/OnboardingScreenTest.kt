package app.hannun.app

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunTheme
import app.hannun.feature.onboarding.OnboardingScreen
import app.hannun.feature.onboarding.OnboardingState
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
class OnboardingScreenTest {
    @Test
    fun `instructions describe choosing a rating before seeing the answer`() {
        compose.setContent { HannunTheme { OnboardingScreen(OnboardingState(step = 1, loading = false), {}, {}, {}, {}) } }
        compose
            .onNodeWithText(
                "Swipe left or choose Again when unsure. Swipe right or choose Got it when you know.",
            ).performScrollTo()
            .assertIsDisplayed()
    }

    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `A11Y-04 continue and skip are visible 48 dp targets and dispatch actions`() {
        var next = 0
        var skip = 0
        compose.setContent {
            HannunTheme {
                Box(Modifier.fillMaxSize()) {
                    OnboardingScreen(OnboardingState(loading = false), { next++ }, {}, { skip++ }, {})
                }
            }
        }
        compose
            .onNodeWithText("Continue")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        compose
            .onNodeWithText("Skip")
            .assertIsDisplayed()
            .assertHeightIsAtLeast(48.dp)
            .performClick()
        next shouldBe 1
        skip shouldBe 1
    }

    @Test
    @Config(qualifiers = "en-w360dp-h640dp-mdpi")
    fun `large text keeps primary action visible on short screen`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                HannunTheme {
                    OnboardingScreen(OnboardingState(step = 1, loading = false), {}, {}, {}, {})
                }
            }
        }
        compose.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h640dp-mdpi")
    fun `advancing a scrolled introduction opens the next page at its heading`() {
        val step = mutableIntStateOf(0)
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                HannunTheme {
                    OnboardingScreen(OnboardingState(step = step.intValue, loading = false), { step.intValue++ }, {}, {}, {})
                }
            }
        }
        compose.onNodeWithContentDescription("Korean lettering on an example sign in a public corridor.").performScrollTo()
        compose.onNodeWithText("Continue").performClick()
        compose.onNodeWithText("Read. Choose.\nSee the meaning.").assertIsDisplayed()
        (compose.onNodeWithText("Read. Choose.\nSee the meaning.").getUnclippedBoundsInRoot().top >= 60.dp) shouldBe true
    }

    @Test
    fun `read failure exposes retry without advancing or skipping`() {
        var retries = 0
        compose.setContent {
            HannunTheme {
                OnboardingScreen(OnboardingState(loading = false, loadFailed = true), {}, {}, {}, {}, onRetry = { retries++ })
            }
        }
        compose.onNodeWithText("Try again").assertIsDisplayed().performClick()
        compose.onAllNodesWithText("Continue").assertCountEquals(0)
        compose.onAllNodesWithText("Skip").assertCountEquals(0)
        retries shouldBe 1
    }

    @Test
    @Config(qualifiers = "en-w360dp-h640dp-mdpi")
    fun `privacy back action remains reachable with large text`() {
        var backs = 0
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                HannunTheme { PrivacyInformation { backs++ } }
            }
        }
        compose
            .onNodeWithText("Back")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        backs shouldBe 1
    }
}
