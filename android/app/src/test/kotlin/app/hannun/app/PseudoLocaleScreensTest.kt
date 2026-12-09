package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppSettings
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.model.SessionStatus
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.domain.usecase.HomeSummary
import app.hannun.core.domain.usecase.SessionResult
import app.hannun.core.testing.aSession
import app.hannun.core.testing.anEvent
import app.hannun.feature.home.HomeState
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.LearnIntent
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.onboarding.OnboardingScreen
import app.hannun.feature.onboarding.OnboardingState
import app.hannun.feature.result.ResultScreen
import app.hannun.feature.result.ResultState
import app.hannun.feature.settings.PrivacyScreen
import app.hannun.feature.settings.SettingsScreen
import app.hannun.feature.settings.SettingsState
import coil3.ImageLoader
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-rXA-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PseudoLocaleScreensTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        compose.setContent { HannunTheme(content = content) }
        compose.activity.resources.configuration.locales[0]
            .toLanguageTag() shouldBe "en-XA"
        check(compose.activity.getString(app.hannun.feature.home.R.string.home_start).startsWith("[")) {
            "Expanded pseudolocalized resources were not loaded"
        }
    }

    private fun action(
        resource: Int,
        scroll: Boolean = true,
    ) {
        val text = compose.activity.getString(resource)
        val node = compose.onNode(hasText(text) and hasClickAction())
        if (scroll) node.performScrollTo()
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        check(textFitsLayout(layout)) { "Pseudo locale action overflows: $text; size=${layout.size}; lines=${layout.lineCount}" }
    }

    @Test
    fun `L10N-23 home expanded strings remain readable`() {
        show { HomeWithNavigation(HomeState(summary = HomeSummary(10, 3, 10, 7, 10, null)), {}, {}) }
        verifyNativeSnapshot(compose, "pseudo-home.png")
        action(app.hannun.feature.home.R.string.home_start)
    }

    @Test
    fun `L10N-23 learning expanded actions stay visible on a short screen`() {
        val card = CardUi(CardId("a"), Category.DAILY, "화장실", "unused answer", "a.webp", "a.ogg")
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        val loaded = AtomicBoolean(false)
        val loader = ImageLoader.Builder(compose.activity).build()
        show {
            LearnScreen(
                state,
                { if (it is LearnIntent.ImageLoaded) loaded.set(true) },
                loader,
                { app.hannun.feature.home.R.drawable.home_cover },
            )
        }
        compose.waitUntil(15_000) { loaded.get() }
        verifyNativeSnapshot(compose, "pseudo-learn.png")
        action(app.hannun.feature.learn.R.string.learn_again, false)
        action(app.hannun.feature.learn.R.string.learn_got_it, false)
        loader.shutdown()
    }

    @Test
    fun `L10N-23 result expanded actions scroll without truncation`() {
        val session = aSession(status = SessionStatus.RESULT_PENDING, undoableEventId = "e3")
        val view =
            SessionRules.view(
                session,
                listOf(anEvent("e1", card = "c1"), anEvent("e2", card = "c2"), anEvent("e3", card = "c3", rating = Rating.AGAIN)),
            )
        show { ResultScreen(ResultState(SessionResult(view, 0, view.missedCardIds)), {}) }
        verifyNativeSnapshot(compose, "pseudo-result.png")
        action(app.hannun.feature.result.R.string.result_home)
        action(app.hannun.feature.result.R.string.result_undo)
    }

    @Test
    fun `L10N-23 settings expanded rows remain reachable`() {
        show {
            SettingsScreen(
                SettingsState(AppSettings(), loading = false, packVersion = "base-1", publishedCount = 10),
                {},
                "0.1-test",
                {},
                {},
                {},
                {},
            )
        }
        verifyNativeSnapshot(compose, "pseudo-settings.png")
        action(app.hannun.feature.settings.R.string.settings_reset)
        action(app.hannun.feature.settings.R.string.settings_contact)
    }

    @Test
    fun `L10N-23 privacy expanded copy keeps its back action`() {
        show { PrivacyScreen {} }
        verifyNativeSnapshot(compose, "pseudo-privacy.png")
        action(app.hannun.feature.settings.R.string.settings_back)
    }

    private fun onboarding(step: Int) {
        show { OnboardingScreen(OnboardingState(step, loading = false), {}, {}, {}, {}) }
        verifyNativeSnapshot(compose, "pseudo-onboarding-${step + 1}.png")
        action(
            if (step ==
                2
            ) {
                app.hannun.feature.onboarding.R.string.onboarding_start
            } else {
                app.hannun.feature.onboarding.R.string.onboarding_continue
            },
            false,
        )
    }

    @Test fun `L10N-23 first introduction accepts expanded copy`() {
        onboarding(0)
    }

    @Test fun `L10N-23 second introduction accepts expanded copy`() {
        onboarding(1)
    }

    @Test fun `L10N-23 final introduction accepts expanded copy`() {
        onboarding(2)
    }
}
