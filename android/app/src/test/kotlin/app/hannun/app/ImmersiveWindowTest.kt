package app.hannun.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import app.hannun.core.designsystem.HannunDialog
import app.hannun.core.designsystem.HannunSheet
import app.hannun.core.designsystem.HannunTheme
import app.hannun.core.designsystem.HannunWindowFrame
import io.kotest.matchers.shouldBe
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

@Suppress("DEPRECATION")
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ImmersiveWindowTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `content avoids system bars appearing after a window configuration change`() {
        val insets = mutableStateOf(WindowInsets(0, 0, 0, 0))
        compose.setContent {
            HannunWindowFrame(insets.value) {
                Box(Modifier.fillMaxSize().testTag("window-body"))
            }
        }
        val original = compose.onNodeWithTag("window-body").getUnclippedBoundsInRoot()
        original.top shouldBe 0.dp
        compose.runOnIdle { insets.value = WindowInsets(0, 24, 0, 16) }
        val bounds = compose.onNodeWithTag("window-body").getUnclippedBoundsInRoot()
        bounds.top shouldBe 24.dp
        bounds.bottom shouldBe original.bottom - 16.dp
    }

    @Test
    fun `a bottom sheet hides system bars in its own window`() {
        compose.setContent { HannunTheme { HannunSheet({}) { Text("Test sheet") } } }
        compose.waitForIdle()
        val window = requireNotNull(ShadowDialog.getLatestDialog().window)
        (window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) shouldBe true
        (window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_HIDE_NAVIGATION != 0) shouldBe true
        window.decorView.systemUiVisibility = 0
        val observer = window.decorView.viewTreeObserver
        observer.javaClass
            .getDeclaredMethod("dispatchOnWindowFocusChange", Boolean::class.javaPrimitiveType)
            .apply {
                isAccessible = true
            }.invoke(observer, true)
        (window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) shouldBe true
    }

    @Test
    fun `a confirmation dialog preserves immersive mode`() {
        compose.setContent { HannunTheme { HannunDialog("Title", "Message", "Confirm", "Cancel", {}, {}) } }
        compose.waitForIdle()
        val window = requireNotNull(ShadowDialog.getLatestDialog().window)
        (window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) shouldBe true
    }

    @Test
    @Config(sdk = [28], qualifiers = "en-w360dp-h800dp-night-mdpi")
    fun `transient status icons stay readable over the light app in system dark mode`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            val flags =
                controller
                    .get()
                    .window.decorView.systemUiVisibility
            (flags and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR != 0) shouldBe true
        }
    }

    @Test
    fun `activity restores immersive mode when window focus returns`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.window.decorView.systemUiVisibility = 0
            activity.onWindowFocusChanged(true)
            (activity.window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) shouldBe true
        }
    }
}
