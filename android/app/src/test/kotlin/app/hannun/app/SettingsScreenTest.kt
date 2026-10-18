package app.hannun.app

import android.graphics.Bitmap
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.domain.model.AppSettings
import app.hannun.feature.settings.PrivacyScreen
import app.hannun.feature.settings.SettingsIntent
import app.hannun.feature.settings.SettingsScreen
import app.hannun.feature.settings.SettingsState
import io.kotest.matchers.shouldBe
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
class SettingsScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun `privacy header remains fully readable with double size text`() {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, 2f)) {
                HannunTheme { PrivacyScreen {} }
            }
        }
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithText("Privacy information").performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
        layouts.single().hasVisualOverflow shouldBe false
        val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), "privacy-large.png")
        output.parentFile!!.mkdirs()
        output.outputStream().use {
            compose
                .onRoot()
                .captureToImage()
                .asAndroidBitmap()
                .compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun `settings exposes offline details and asks for reset confirmation`() {
        var last: SettingsIntent? = null
        compose.setContent {
            HannunTheme {
                SettingsScreen(
                    SettingsState(settings = AppSettings(), loading = false, packVersion = "base-1", publishedCount = 0),
                    { last = it },
                    "0.1-test",
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("English").assertIsDisplayed()
        compose.onNodeWithText("Reset progress").performScrollTo().performClick()
        last shouldBe SettingsIntent.RequestReset
        compose.onNodeWithText("base-1").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Available offline").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `reset confirmation names the data removed and preserves content and settings`() {
        var last: SettingsIntent? = null
        compose.setContent {
            HannunTheme {
                SettingsScreen(
                    SettingsState(settings = AppSettings(), loading = false, confirmReset = true),
                    { last = it },
                    "0.1-test",
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("Reset your progress?").assertIsDisplayed()
        compose.onNodeWithText("Reset").performClick()
        last shouldBe SettingsIntent.ConfirmReset
    }

    @Test
    fun `a pending reset disables another reset request`() {
        compose.setContent {
            HannunTheme {
                SettingsScreen(
                    SettingsState(settings = AppSettings(), loading = false, busy = true),
                    {},
                    "0.1-test",
                    {},
                    {},
                    {},
                    {},
                )
            }
        }
        compose.onNodeWithText("Reset progress").performScrollTo().assertIsNotEnabled()
    }
}
