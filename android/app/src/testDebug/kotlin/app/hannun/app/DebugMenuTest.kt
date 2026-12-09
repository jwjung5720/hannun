package app.hannun.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.hannun.core.designsystem.HannunTheme
import io.kotest.matchers.shouldBe
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class DebugMenuTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `E2E-10 debug menu changes only injected dates and photo behavior and previews never save learning`() {
        val initial = DebugTools.options.value
        try {
            val root = createAppContainer(compose.activity)
            runBlocking { root.settings.update { it.copy(onboarded = true) } }
            compose.setContent { HannunTheme { HannunApp(root) } }
            waitFor("Find your way.")
            compose.onNodeWithContentDescription("Settings").performClick()
            waitFor("Development tools")
            val before = root.currentTime.today()
            compose.onNodeWithText("Advance one day").performScrollTo().performClick()
            root.currentTime.today() shouldBe before.plusDays(1)
            compose.onNodeWithContentDescription("Simulate photo errors").performScrollTo().performClick()
            root.imageModel("images/restroom.webp") shouldBe "file:///hannun-missing-debug-photo.webp"
            compose.onNodeWithText("Preview result screen").performScrollTo().performClick()
            waitFor("Close preview")
            runBlocking { root.learningStore.transaction { it.openSession() } } shouldBe null
        } finally {
            DebugTools.setDays(initial.days)
            DebugTools.photos(initial.photoFailures)
            DebugTools.ink(initial.inkTheme)
        }
    }

    private fun waitFor(text: String) {
        compose.waitUntil(15_000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    }
}
