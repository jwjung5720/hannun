package app.hannun.app

import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.material3.Text
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import app.hannun.core.designsystem.HannunDialog
import app.hannun.core.designsystem.HannunSheet
import app.hannun.core.designsystem.HannunTheme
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
    fun `activity restores immersive mode when window focus returns`() {
        Robolectric.buildActivity(MainActivity::class.java).setup().use { controller ->
            val activity = controller.get()
            activity.window.decorView.systemUiVisibility = 0
            activity.onWindowFocusChanged(true)
            (activity.window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_FULLSCREEN != 0) shouldBe true
        }
    }
}
