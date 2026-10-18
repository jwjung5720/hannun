package app.hannun.app

import android.content.Context
import android.content.res.Configuration
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppLanguage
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
import app.hannun.feature.home.HomeScreen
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
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.ParameterizedRobolectricTestRunner.Parameters
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocaleScreenMatrixTest(
    private val tag: String,
    private val scale: Float,
) {
    companion object {
        @JvmStatic
        @Parameters(name = "{0}-{1}")
        fun configurations(): List<Array<Any>> =
            listOf(
                arrayOf("en", 1f),
                arrayOf("en", 1.3f),
                arrayOf("en", 2f),
                arrayOf("ja", 1f),
                arrayOf("ja", 1.3f),
                arrayOf("ja", 2f),
                arrayOf("ar-XB", 2f),
            )
    }

    private lateinit var localized: Context

    private fun snapshot(name: String) = verifyNativeSnapshot(compose, "matrix-$tag-$scale-$name")

    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun show(content: @Composable () -> Unit) {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        val configuration =
            Configuration(compose.activity.resources.configuration).apply {
                setLocales(LocaleList.forLanguageTags(tag))
                fontScale = scale
            }
        localized = compose.activity.createConfigurationContext(configuration)
        localized.resources.configuration.locales[0]
            .toLanguageTag() shouldBe tag
        compose.setContent {
            CompositionLocalProvider(
                LocalContext provides localized,
                LocalConfiguration provides configuration,
                LocalResources provides localized.resources,
                LocalDensity provides Density(1f, scale),
                LocalLayoutDirection provides if (tag == "ar-XB") LayoutDirection.Rtl else LayoutDirection.Ltr,
            ) {
                HannunTheme(japanese = tag == "ja", content = content)
            }
        }
    }

    private fun action(
        resource: Int,
        scroll: Boolean = true,
    ) {
        val text = localized.getString(resource)
        val node = compose.onNode(hasText(text) and hasClickAction())
        if (scroll) node.performScrollTo()
        node.assertIsDisplayed()
        val layouts = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        val layout = layouts.single()
        check(
            textFitsLayout(layout),
        ) { "Locale matrix action overflows ($tag, $scale): $text; size=${layout.size}; lines=${layout.lineCount}" }
        if (resource == app.hannun.feature.learn.R.string.learn_again || resource == app.hannun.feature.learn.R.string.learn_got_it) {
            layout.lineCount shouldBe 1
        }
    }

    @Test
    fun `L10N-24-26 home expanded strings remain readable`() {
        show { HomeScreen(HomeState(summary = HomeSummary(10, 3, 10, 7, 10, null)), {}, {}) }
        snapshot("home.png")
        action(app.hannun.feature.home.R.string.home_start)
    }

    @Test
    fun `L10N-24-26 learning expanded actions stay visible on a short screen`() {
        val card =
            CardUi(
                CardId("a"),
                Category.DAILY,
                "화장실",
                "unused answer",
                "a.webp",
                "a.ogg",
                reading =
                    if (tag ==
                        "ja"
                    ) {
                        "ファジャンシル"
                    } else {
                        null
                    },
            )
        val state = LearnReducer(listOf(card)).initial(SessionRules.view(aSession(cardIds = listOf("a")), emptyList())).state
        val loaded = AtomicBoolean(false)
        val loader = ImageLoader.Builder(compose.activity).build()
        show {
            LearnScreen(
                state,
                { if (it is LearnIntent.ImageLoaded) loaded.set(true) },
                loader,
                { app.hannun.feature.home.R.drawable.home_cover },
                showJapaneseReading = tag == "ja",
            )
        }
        compose.waitUntil(15_000) { loaded.get() }
        snapshot("learn.png")
        action(app.hannun.feature.learn.R.string.learn_again, false)
        action(app.hannun.feature.learn.R.string.learn_got_it, false)
        loader.shutdown()
    }

    @Test
    fun `L10N-24-26 result expanded actions scroll without truncation`() {
        val session = aSession(status = SessionStatus.RESULT_PENDING, undoableEventId = "e3")
        val view =
            SessionRules.view(
                session,
                listOf(anEvent("e1", card = "c1"), anEvent("e2", card = "c2"), anEvent("e3", card = "c3", rating = Rating.AGAIN)),
            )
        show { ResultScreen(ResultState(SessionResult(view, 0, view.missedCardIds)), {}) }
        snapshot("result.png")
        action(app.hannun.feature.result.R.string.result_home)
        action(app.hannun.feature.result.R.string.result_undo)
    }

    @Test
    fun `L10N-24-26 settings expanded rows remain reachable`() {
        show {
            SettingsScreen(
                SettingsState(AppSettings(), loading = false, packVersion = "base-1", publishedCount = 10),
                {},
                "0.1-test",
                {},
                {},
                {},
                {},
                language = if (tag == "ja") AppLanguage.JA else AppLanguage.EN,
            )
        }
        snapshot("settings.png")
        action(app.hannun.feature.settings.R.string.settings_reset)
        action(app.hannun.feature.settings.R.string.settings_contact)
    }

    @Test
    fun `L10N-24-26 privacy expanded copy keeps its back action`() {
        show { PrivacyScreen {} }
        snapshot("privacy.png")
        action(app.hannun.feature.settings.R.string.settings_back)
    }

    private fun onboarding(step: Int) {
        show { OnboardingScreen(OnboardingState(step, loading = false), {}, {}, {}, {}) }
        if (step == 1) {
            val number = localized.getString(app.hannun.feature.onboarding.R.string.onboarding_number_one)
            val layouts = mutableListOf<TextLayoutResult>()
            compose
                .onNodeWithText(
                    number,
                    useUnmergedTree = true,
                ).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            layouts.single().lineCount shouldBe 1
            check(textFitsLayout(layouts.single()))
        }
        snapshot("onboarding-${step + 1}.png")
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

    @Test fun `L10N-24-26 first introduction accepts expanded copy`() {
        onboarding(0)
    }

    @Test fun `L10N-24-26 second introduction accepts expanded copy`() {
        onboarding(1)
    }

    @Test fun `L10N-24-26 final introduction accepts expanded copy`() {
        onboarding(2)
    }
}
