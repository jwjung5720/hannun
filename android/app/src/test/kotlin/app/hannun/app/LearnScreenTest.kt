package app.hannun.app

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.testing.aSession
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.CommitSource
import app.hannun.feature.learn.LearnIntent
import app.hannun.feature.learn.LearnPhase
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.learn.MotionMode
import app.hannun.feature.learn.OperationKind
import app.hannun.feature.learn.PendingOperation
import coil3.ImageLoader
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
class LearnScreenTest {
    @get:Rule val compose = createComposeRule()
    private val cards =
        listOf(
            "a",
            "b",
            "c",
        ).map { CardUi(CardId(it), Category.DAILY, "표지$it", "secret meaning $it", "$it.webp", "$it.ogg") }
    private val initial = LearnReducer(cards).initial(SessionRules.view(aSession(cardIds = listOf("a", "b", "c")), emptyList())).state

    @Test
    fun `image recovery controls are disabled while a skip is being saved`() {
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial.copy(imageError = true, operation = PendingOperation(OperationKind.SKIP, 1)),
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithText("Retry image").assertIsNotEnabled()
        compose.onNodeWithText("Skip sign").assertIsNotEnabled()
    }

    @Test
    fun `UI-01 and 02 front and accessibility tree never contain the answer and tap only nudges`() {
        var last: LearnIntent? = null
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    { last = it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose
            .onAllNodes(
                hasText("secret meaning", substring = true) or hasContentDescription("secret meaning", substring = true),
            ).assertCountEquals(0)
        compose.onNodeWithText("표지a").assertIsDisplayed()
        compose.onNodeWithTag("learn-card").performTouchInput { click() }
        last shouldBe LearnIntent.CardTapped
    }

    @Test
    fun `UI-05 and 06 buttons and physical arrow keys dispatch the same rating intents`() {
        var last: LearnIntent? = null
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    { last = it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithText("Again").performClick()
        last shouldBe LearnIntent.Commit(Rating.AGAIN, CommitSource.BUTTON)
        compose.onNodeWithText("Got it").performClick()
        last shouldBe LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON)
        compose.onNodeWithTag("learn-screen").performKeyInput {
            keyDown(Key.DirectionLeft)
            keyUp(Key.DirectionLeft)
        }
        last shouldBe LearnIntent.Commit(Rating.AGAIN, CommitSource.KEY)
        compose.onNodeWithTag("learn-screen").performKeyInput {
            keyDown(Key.DirectionRight)
            keyUp(Key.DirectionRight)
        }
        last shouldBe LearnIntent.Commit(Rating.GOT_IT, CommitSource.KEY)
    }

    @Test
    fun `GES-15 dragging from the zoom control never starts a rating gesture`() {
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithContentDescription("Enlarge sign photo").performTouchInput { swipeLeft() }
        events.filterIsInstance<LearnIntent.Commit>().size shouldBe 0
        events.count { it == LearnIntent.CardTapped } shouldBe 0
    }

    @Test
    fun `drag updates graphics layers without recomposing the card stack`() {
        var compositions = 0
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    onCardComposition = { compositions++ },
                )
            }
        }
        compose.waitForIdle()
        val before = compositions
        compose.onNodeWithTag("learn-card").performTouchInput { swipe(center, center + Offset(100f, 0f), durationMillis = 160) }
        compose.waitForIdle()
        compositions shouldBe before
        events.filterIsInstance<LearnIntent.Commit>().single() shouldBe LearnIntent.Commit(Rating.GOT_IT, CommitSource.SWIPE)
    }

    @Test
    fun `GES-11 cancelling a long drag restores the card without rating`() {
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        val before = compose.onNodeWithText("표지a", useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithTag("learn-card").performTouchInput {
            down(center)
            moveBy(Offset(100f, 0f))
            cancel()
        }
        compose.waitForIdle()
        events.filterIsInstance<LearnIntent.Commit>().size shouldBe 0
        compose.onNodeWithText("표지a", useUnmergedTree = true).getUnclippedBoundsInRoot() shouldBe before
    }

    @Test
    fun `RTL keeps physical left swipe and the left action mapped to again`() {
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                HannunTheme {
                    LearnScreen(
                        initial,
                        { events += it },
                        ImageLoader.Builder(LocalContext.current).build(),
                        { app.hannun.feature.home.R.drawable.home_cover },
                    )
                }
            }
        }
        compose.onNodeWithTag("learn-card").performTouchInput { swipe(center, center - Offset(100f, 0f), durationMillis = 160) }
        events.filterIsInstance<LearnIntent.Commit>().single() shouldBe LearnIntent.Commit(Rating.AGAIN, CommitSource.SWIPE)
        val again = compose.onNodeWithText("Again").getUnclippedBoundsInRoot()
        val known = compose.onNodeWithText("Got it").getUnclippedBoundsInRoot()
        (again.left < known.left) shouldBe true
    }

    @Test
    fun `UI-08 rear cards request the actual next photos and extend below the front card`() {
        val paths = mutableSetOf<String>()
        compose.setContent {
            HannunTheme {
                LearnScreen(initial, {}, ImageLoader.Builder(LocalContext.current).build(), {
                    paths += it
                    app.hannun.feature.home.R.drawable.home_cover
                })
            }
        }
        compose.waitForIdle()
        paths shouldBe setOf("a.webp", "b.webp", "c.webp")
        val front = compose.onNodeWithTag("learn-card").getUnclippedBoundsInRoot()
        listOf(1, 2).forEach { depth ->
            val back = compose.onNodeWithTag("learn-back-$depth", useUnmergedTree = true).getUnclippedBoundsInRoot()
            (back.bottom > front.bottom) shouldBe true
        }
    }

    @Test
    fun `UI-26 reduced motion finishes a flight without advancing the animation clock`() {
        compose.mainClock.autoAdvance = false
        val events = mutableListOf<LearnIntent>()
        val saving = initial.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT), motion = MotionMode.REDUCED)
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    saving,
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.runOnIdle { events.filterIsInstance<LearnIntent.FlightFinished>().single() shouldBe LearnIntent.FlightFinished(1) }
    }

    @Test
    @Config(qualifiers = "en-w360dp-h640dp-mdpi")
    fun `UI-27 short screen with double size text keeps both rating actions visible`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)) {
                HannunTheme {
                    LearnScreen(
                        initial,
                        {},
                        ImageLoader.Builder(LocalContext.current).build(),
                        { app.hannun.feature.home.R.drawable.home_cover },
                    )
                }
            }
        }
        compose.onNodeWithText("Again").assertIsDisplayed()
        compose.onNodeWithText("Got it").assertIsDisplayed()
    }
}
