package app.hannun.app

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.hannun.core.designsystem.HannunTheme
import app.hannun.feature.onboarding.OnboardingScreen
import app.hannun.feature.onboarding.OnboardingState
import io.kotest.matchers.shouldBe
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "en-w360dp-h800dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OnboardingSnapshotTest {
    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `onboarding screenshots match reviewed native baselines at 360 by 800`() {
        compose.activity.enableEdgeToEdge()
        WindowCompat
            .getInsetsController(
                compose.activity.window,
                compose.activity.window.decorView,
            ).hide(WindowInsetsCompat.Type.systemBars())
        val step = mutableIntStateOf(0)
        compose.setContent {
            HannunTheme { key(step.intValue) { OnboardingScreen(OnboardingState(step = step.intValue, loading = false), {}, {}, {}, {}) } }
        }
        repeat(3) { index ->
            compose.runOnIdle { step.intValue = index }
            compose.waitForIdle()
            val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
            bitmap.width shouldBe 360
            bitmap.height shouldBe 800
            val filename = "onboarding-${index + 1}.png"
            val output = File(requireNotNull(System.getProperty("hannun.snapshotOutput")), filename)
            requireNotNull(output.parentFile).mkdirs()
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            val baseline = File(requireNotNull(System.getProperty("hannun.snapshotRoot")), filename)
            if (System.getProperty("hannun.updateSnapshots") == "true") {
                requireNotNull(baseline.parentFile).mkdirs()
                output.copyTo(baseline, overwrite = true)
            }
            check(baseline.isFile) { "Missing reviewed baseline: $baseline" }
            val expected = requireNotNull(BitmapFactory.decodeFile(baseline.path))
            expected.width shouldBe bitmap.width
            expected.height shouldBe bitmap.height
            val actualPixels = IntArray(bitmap.width * bitmap.height)
            val expectedPixels = IntArray(actualPixels.size)
            bitmap.getPixels(actualPixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            expected.getPixels(expectedPixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val changed =
                actualPixels.indices.count { pixel ->
                    listOf(0, 8, 16).any { shift ->
                        abs((actualPixels[pixel] shr shift and 255) - (expectedPixels[pixel] shr shift and 255)) > 8
                    }
                }
            check(changed.toDouble() / actualPixels.size <= 0.01) { "Snapshot differs: $filename; changed pixels=$changed. See $output" }
            val referenceRoot = File(requireNotNull(System.getProperty("hannun.htmlReference")))
            val reference = requireNotNull(BitmapFactory.decodeFile(File(referenceRoot, filename).path))
            reference.width shouldBe bitmap.width
            reference.height shouldBe bitmap.height
            val htmlPixels = IntArray(actualPixels.size)
            reference.getPixels(htmlPixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val error =
                actualPixels.indices
                    .sumOf { pixel ->
                        listOf(0, 8, 16).sumOf { shift ->
                            abs((actualPixels[pixel] shr shift and 255) - (htmlPixels[pixel] shr shift and 255)).toLong()
                        }
                    }.toDouble() / (actualPixels.size * 3.0 * 255.0)
            // Chrome/Android font metrics and rasterization differ; native regressions use the tighter gate above.
            check(error <= 0.05) { "HTML comparison exceeds 5% mean RGB error: $filename = $error" }
            val metrics = JSONObject(File(referenceRoot, "metrics.json").readText()).getJSONArray("screens").getJSONObject(index)
            val button = compose.onNodeWithText(if (index == 2) "Let’s start" else "Continue").getUnclippedBoundsInRoot()
            check(abs(button.top.value - metrics.getJSONObject("button").getDouble("y")) <= 2.0)
            check(abs(button.bottom.value - button.top.value - metrics.getJSONObject("button").getDouble("height")) <= 2.0)
            if (index == 0) {
                val photo =
                    compose
                        .onNodeWithContentDescription(
                            "Korean lettering on an example sign in a public corridor.",
                        ).getUnclippedBoundsInRoot()
                val htmlPhoto = metrics.getJSONObject("photo")
                check(abs(photo.top.value - htmlPhoto.getDouble("y")) <= 8.0)
                check(abs(photo.right.value - photo.left.value - htmlPhoto.getDouble("width")) <= 1.0)
                check(abs(photo.bottom.value - photo.top.value - htmlPhoto.getDouble("height")) <= 1.0)
            }
        }
    }
}
