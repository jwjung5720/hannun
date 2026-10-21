package app.hannun.app

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.moveBy
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AudioState
import app.hannun.core.domain.model.AudioStatus
import app.hannun.core.domain.model.CardId
import app.hannun.core.domain.model.Category
import app.hannun.core.domain.model.Rating
import app.hannun.core.domain.rules.SessionRules
import app.hannun.core.testing.aSession
import app.hannun.feature.learn.AnswerStrip
import app.hannun.feature.learn.CardUi
import app.hannun.feature.learn.CommitSource
import app.hannun.feature.learn.LearnEffect
import app.hannun.feature.learn.LearnError
import app.hannun.feature.learn.LearnIntent
import app.hannun.feature.learn.LearnPhase
import app.hannun.feature.learn.LearnReducer
import app.hannun.feature.learn.LearnRetry
import app.hannun.feature.learn.LearnScreen
import app.hannun.feature.learn.MotionMode
import app.hannun.feature.learn.OperationKind
import app.hannun.feature.learn.PendingOperation
import coil3.ImageLoader
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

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
    fun `A11Y-02 card actions expose both ratings and disappear during a pending save`() {
        val state = mutableStateOf(initial)
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(state.value, {
                    events += it
                }, ImageLoader.Builder(LocalContext.current).build(), { app.hannun.feature.home.R.drawable.home_cover })
            }
        }
        val actions = compose.onNodeWithTag("learn-card").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        actions.map { it.label } shouldBe listOf("Again", "Got it")
        compose.runOnIdle { actions.forEach { it.action() shouldBe true } }
        events.filterIsInstance<LearnIntent.Commit>().map { it.direction } shouldBe listOf(Rating.AGAIN, Rating.GOT_IT)
        compose.runOnIdle { state.value = initial.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT)) }
        compose
            .onNodeWithTag("learn-card")
            .fetchSemanticsNode()
            .config
            .getOrNull(SemanticsActions.CustomActions)
            .orEmpty() shouldBe
            emptyList()
    }

    @Test
    fun `A11Y-01 Korean card speech carries a Korean locale without exposing the answer`() {
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        val text = compose.onNodeWithTag("learn-card").fetchSemanticsNode().config[SemanticsProperties.Text]
        text.any { line ->
            line.spanStyles.any {
                it.item.localeList
                    ?.get(0)
                    ?.language == "ko"
            }
        } shouldBe true
        text.any { it.text.contains("secret meaning") } shouldBe false
    }

    @Test
    fun `a language refresh cannot dispose the animation that releases a saved rating`() {
        compose.mainClock.autoAdvance = false
        val state = mutableStateOf(initial.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT), token = 1))
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(state.value, {
                    events += it
                }, ImageLoader.Builder(LocalContext.current).build(), { app.hannun.feature.home.R.drawable.home_cover })
            }
        }
        compose.mainClock.advanceTimeBy(32)
        compose.runOnIdle { state.value = state.value.copy(localizing = true) }
        compose.mainClock.advanceTimeBy(1_000)
        compose.runOnIdle { events.count { it == LearnIntent.FlightFinished(1) } shouldBe 1 }
    }

    @Test
    fun `UI-20 saving ignores back instead of opening a leave confirmation`() {
        val events = mutableListOf<LearnIntent>()
        lateinit var back: androidx.activity.OnBackPressedDispatcher
        compose.setContent {
            back =
                androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!
                    .onBackPressedDispatcher
            HannunTheme {
                LearnScreen(
                    initial.copy(phase = LearnPhase.Committing(1, Rating.GOT_IT)),
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.runOnIdle { back.onBackPressed() }
        events.filterIsInstance<LearnIntent.LeaveClicked>().size shouldBe 0
        compose.onNodeWithContentDescription("Save and leave session").assertIsNotEnabled()
    }

    @Test
    fun `opening zoom during an unfinished drag restores the card after closing`() {
        val effects = kotlinx.coroutines.flow.MutableSharedFlow<LearnEffect>(extraBufferCapacity = 1)
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects,
                )
            }
        }
        val origin = compose.onNodeWithText("표지a", useUnmergedTree = true).getUnclippedBoundsInRoot()
        compose.onNodeWithTag("learn-card").performTouchInput {
            down(center)
            moveBy(Offset(100f, 0f))
        }
        compose.runOnIdle { effects.tryEmit(LearnEffect.OpenZoom(cards.first().id)) }
        compose.onNodeWithContentDescription("Close photo").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("표지a", useUnmergedTree = true).getUnclippedBoundsInRoot() shouldBe origin
    }

    @Test
    fun `back closes zoom before requesting to leave and blocks background ratings`() {
        val events = mutableListOf<LearnIntent>()
        lateinit var back: androidx.activity.OnBackPressedDispatcher
        compose.setContent {
            back =
                androidx.activity.compose.LocalOnBackPressedDispatcherOwner.current!!
                    .onBackPressedDispatcher
            HannunTheme {
                LearnScreen(
                    initial,
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    flowOf(LearnEffect.OpenZoom(cards.first().id)),
                )
            }
        }
        compose.onNodeWithText("Again").assertIsNotEnabled()
        compose.runOnIdle { back.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithText("Look a little closer.").assertDoesNotExist()
        events.filterIsInstance<LearnIntent.LeaveClicked>().size shouldBe 0
        compose.onNodeWithContentDescription("Enlarge sign photo").assertIsFocused()
    }

    @Test
    fun `UI-14 save failure exposes an explicit retry that dispatches only the original failed action`() {
        val events = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial.copy(error = LearnError.STORAGE, retry = LearnRetry.Rate(Rating.AGAIN)),
                    { events += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithText("Try again").assertIsDisplayed().performClick()
        events.filter { it == LearnIntent.RetryFailed || it is LearnIntent.Commit } shouldBe listOf(LearnIntent.RetryFailed)
        compose.onNodeWithText("표지a").assertIsDisplayed()
    }

    @Test
    fun `UI-25 photo zoom visibility and scale survive saved instance state restoration`() {
        val restoration = StateRestorationTester(compose)
        restoration.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects = flowOf(LearnEffect.OpenZoom(cards[0].id)),
                )
            }
        }
        compose.onNodeWithTag("learn-zoom-viewport").performTouchInput { doubleClick() }
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithText("Look a little closer.").assertIsDisplayed()
        compose
            .onNodeWithContentDescription(
                "Photo zoom",
            ).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current shouldBe
            2f
    }

    @Test
    fun `GES-16 zoom double tap and reset never rate a card and closing preserves its answer strip`() {
        val intents = mutableListOf<LearnIntent>()
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial.copy(strip = AnswerStrip(cards[1], Rating.GOT_IT, 2)),
                    { intents += it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects = flowOf(LearnEffect.OpenZoom(cards[0].id)),
                )
            }
        }
        compose.onNodeWithText("Look a little closer.").assertIsDisplayed()
        compose.onNodeWithTag("learn-zoom-viewport").performTouchInput { doubleClick() }
        compose
            .onNodeWithContentDescription(
                "Photo zoom",
            ).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current shouldBe
            2f
        compose.onNodeWithTag("learn-zoom-viewport").performTouchInput { swipeLeft() }
        intents.filterIsInstance<LearnIntent.Commit>().size shouldBe 0
        compose.onNodeWithText("Reset").performClick()
        compose
            .onNodeWithContentDescription(
                "Photo zoom",
            ).fetchSemanticsNode()
            .config[SemanticsProperties.ProgressBarRangeInfo]
            .current shouldBe
            1f
        compose.onNodeWithContentDescription("Close photo").performClick()
        compose.onNodeWithText("표지a").assertIsDisplayed()
        compose.onNodeWithText("secret meaning b").assertIsDisplayed()
        compose.onNodeWithContentDescription("Enlarge sign photo").assertIsFocused()
    }

    @Test
    fun `the footer keeps a stop action when the playing previous answers strip has expired`() {
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    audio = AudioState(AudioStatus.PLAYING, cards[1].id),
                )
            }
        }
        compose.onNodeWithContentDescription("Stop audio").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [35], qualifiers = "en-w360dp-h640dp-mdpi")
    fun `UI-27 a long previous answer at double font size keeps both rating actions and audio visible`() {
        val previous = cards[1].copy(meaning = "A very long explanation of the previous sign that needs to be truncated")
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, 2f)) {
                HannunTheme {
                    LearnScreen(
                        initial.copy(strip = AnswerStrip(previous, Rating.GOT_IT, 6)),
                        {},
                        ImageLoader.Builder(LocalContext.current).build(),
                        { app.hannun.feature.home.R.drawable.home_cover },
                    )
                }
            }
        }
        compose.onNodeWithText("Again").assertIsDisplayed()
        compose.onNodeWithText("Got it").assertIsDisplayed()
        compose.onNodeWithContentDescription("Listen to the previous sign").assertIsDisplayed()
        compose.onNodeWithText(previous.meaning, substring = true).assertIsDisplayed()
        val categories = compose.onAllNodes(hasText("Everyday needs"), useUnmergedTree = true)
        categories.fetchSemanticsNodes().isNotEmpty() shouldBe true
        repeat(categories.fetchSemanticsNodes().size) { index ->
            if (categories[index].getUnclippedBoundsInRoot().top.value < 60f) {
                val layouts = mutableListOf<TextLayoutResult>()
                categories[index].performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                layouts.single().hasVisualOverflow shouldBe false
            }
        }
        val image = compose.onRoot().captureToImage().asAndroidBitmap()
        val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), "learn-answer-large.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `UI-26 reduced motion removes an expired answer without waiting for an animated size transition`() {
        val state = mutableStateOf(initial.copy(motion = MotionMode.REDUCED, strip = AnswerStrip(cards[1], Rating.GOT_IT, 5)))
        compose.mainClock.autoAdvance = false
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    state.value,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithText("secret meaning b").assertIsDisplayed()
        compose.runOnIdle {
            state.value = state.value.copy(strip = null)
            androidx.compose.runtime.snapshots.Snapshot
                .sendApplyNotifications()
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.waitUntil(1_000) { compose.onAllNodes(hasText("secret meaning b")).fetchSemanticsNodes().isEmpty() }
        compose.onNodeWithText("secret meaning b").assertDoesNotExist()
    }

    @Test
    fun `UI-13 the example dialog contains the previous cards Korean phrase and localized meaning`() {
        val previous = cards[1].copy(phraseKorean = "이쪽으로 와 주세요.", phraseText = "This way, please.")
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial.copy(strip = AnswerStrip(previous, Rating.GOT_IT, 3)),
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    effects = flowOf(LearnEffect.OpenPhrase(previous.id)),
                )
            }
        }
        compose.onNodeWithText("Use it out there").assertIsDisplayed()
        compose.onNodeWithText("이쪽으로 와 주세요.").assertIsDisplayed()
        compose.onNodeWithText("This way, please.").assertIsDisplayed()
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithText("Use it out there").assertDoesNotExist()
        compose.onNodeWithText("Got it").assertIsDisplayed()
    }

    @Test
    fun `AUD-04 an audio failure explains retry while keeping rating available`() {
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial,
                    {},
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                    audio = AudioState(AudioStatus.ERROR, cards[0].id),
                )
            }
        }
        compose.onNodeWithText("The audio could not play. Try again.").assertIsDisplayed()
        compose.onNodeWithText("Got it").performClick()
    }

    @Test
    fun `UI-12 and 13 previous answer has independent audio and example actions without blocking the next card`() {
        var last: LearnIntent? = null
        compose.setContent {
            HannunTheme {
                LearnScreen(
                    initial.copy(strip = AnswerStrip(cards[1], Rating.AGAIN, 8)),
                    { last = it },
                    ImageLoader.Builder(LocalContext.current).build(),
                    { app.hannun.feature.home.R.drawable.home_cover },
                )
            }
        }
        compose.onNodeWithText("secret meaning b").assertIsDisplayed().performClick()
        last shouldBe LearnIntent.StripPhraseClicked
        compose.onNodeWithContentDescription("Listen to the previous sign").performClick()
        last shouldBe LearnIntent.StripListenClicked
        compose.onNodeWithText("Got it").performClick()
        last shouldBe LearnIntent.Commit(Rating.GOT_IT, CommitSource.BUTTON)
    }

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
        compose
            .onAllNodes(
                hasText("secret meaning", substring = true) or hasContentDescription("secret meaning", substring = true),
            ).assertCountEquals(0)
        compose.onNodeWithText("표지a").assertIsDisplayed()
        compose.onNodeWithTag("learn-card").performTouchInput { click() }
        events.filter { it == LearnIntent.CardTapped || it is LearnIntent.Commit } shouldBe listOf(LearnIntent.CardTapped)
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
