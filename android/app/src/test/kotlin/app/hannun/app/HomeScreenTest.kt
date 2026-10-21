package app.hannun.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.SessionMode
import app.hannun.core.domain.usecase.HomeSummary
import app.hannun.feature.home.HomeIntent
import app.hannun.feature.home.HomeState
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
class HomeScreenTest {
    @Test
    fun `unfinished learning owns the single primary home action`() {
        compose.setContent {
            HannunTheme {
                HomeWithNavigation(
                    HomeState(
                        summary =
                            HomeSummary(
                                10,
                                3,
                                10,
                                3,
                                10,
                                app.hannun.core.domain.rules.SessionRules
                                    .view(
                                        app.hannun.core.testing
                                            .aSession(),
                                        emptyList(),
                                    ),
                            ),
                    ),
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithTag("home-primary").assertTextEquals("Continue")
        compose.onNodeWithTag("home-new-session").performScrollTo().assertTextEquals("Start learning")
    }

    @Test
    fun `CNT-22 published sights enable the places collection without exposing pending cards`() {
        var selected: HomeIntent? = null
        compose.setContent {
            HannunTheme {
                HomeWithNavigation(
                    HomeState(
                        summary =
                            HomeSummary(
                                1,
                                0,
                                1,
                                0,
                                1,
                                null,
                                availableCategories = setOf(app.hannun.core.domain.model.Category.SIGHTS),
                            ),
                    ),
                    {
                        selected =
                            it
                    },
                    {},
                )
            }
        }
        compose.onNodeWithText("Places to visit").performScrollTo().performClick()
        selected shouldBe
            HomeIntent.SelectCategory(
                app.hannun.core.domain.model.CategoryFilter
                    .Only(app.hannun.core.domain.model.Category.SIGHTS),
            )
    }

    @get:Rule val compose = createComposeRule()

    @Test
    fun `UI-28 caught up cover starts practice`() {
        var intent: HomeIntent? = null
        compose.setContent {
            HannunTheme { HomeWithNavigation(HomeState(summary = HomeSummary(0, 0, 10, 10, 10, null)), { intent = it }, {}) }
        }
        compose.onNodeWithText("Practice again").performScrollTo().performClick()
        intent shouldBe HomeIntent.Start(SessionMode.PRACTICE)
    }

    @Test
    fun `empty published catalog explains why learning is unavailable`() {
        compose.setContent {
            HannunTheme { HomeWithNavigation(HomeState(summary = HomeSummary(0, 0, 0, 0, 0, null)), {}, {}) }
        }
        compose.onNodeWithText("No signs in this collection yet.").assertIsDisplayed()
        compose.onNodeWithText("Practice again").assertIsNotEnabled()
    }

    @Test
    fun `new session dialog has resume replace and cancel actions`() {
        var intent: HomeIntent? = null
        compose.setContent {
            HannunTheme {
                HomeWithNavigation(
                    HomeState(summary = HomeSummary(10, 0, 10, 0, 10, null), pendingMode = SessionMode.TODAY),
                    { intent = it },
                    {},
                )
            }
        }
        compose.onNodeWithText("Resume previous").assertIsDisplayed()
        compose.onNodeWithText("Start new").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        intent shouldBe HomeIntent.DismissConfirmation
    }

    @Test
    fun `saving disables collection controls as well as the primary action`() {
        compose.setContent {
            HannunTheme { HomeWithNavigation(HomeState(summary = HomeSummary(10, 0, 10, 0, 10, null), busy = true), {}, {}) }
        }
        compose.onAllNodes(hasText("Travel essentials") and hasClickAction())[0].assertIsNotEnabled()
        compose.onNodeWithText("Start learning").assertIsNotEnabled()
    }

    @Test
    @Config(qualifiers = "en-w360dp-h640dp-mdpi")
    fun `large text keeps collections and offline information reachable`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                HannunTheme { HomeWithNavigation(HomeState(summary = HomeSummary(10, 0, 10, 0, 10, null)), {}, {}) }
            }
        }
        compose.onNodeWithText("Food & orders").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Photos and audio saved on this device").performScrollTo().assertIsDisplayed()
    }
}
